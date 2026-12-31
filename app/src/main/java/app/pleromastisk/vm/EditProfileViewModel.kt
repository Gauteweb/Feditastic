package app.pleromastisk.vm

import android.net.Uri
import android.text.Html
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pleromastisk.Graph
import app.pleromastisk.R
import app.pleromastisk.data.Account
import app.pleromastisk.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ett profilfelt i skjemaet, som ren tekst. */
data class EditField(val name: String = "", val value: String = "")

/** Skjemaet for «Rediger profil». [avatar]/[header] er nye bilder valgt fra telefonen (null = uendret). */
data class EditProfileState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val original: Account? = null,
    val displayName: String = "",
    val note: String = "",
    val avatar: Uri? = null,
    val header: Uri? = null,
    val fields: List<EditField> = emptyList(),
    /** Nye følgere må godkjennes. */
    val locked: Boolean = false,
    /** Instansens grense for antall profilfelt. */
    val maxFields: Int = 4,
    /** Satt når lagringen er ferdig; skjermen lukkes da. */
    val saved: Account? = null,
) {
    private val originalNote get() = original?.let(::plainNote).orEmpty()
    private val originalFields get() = original?.let(::plainFields).orEmpty()

    /** Feltene som faktisk lagres: rader uten både navn og innhold telles ikke. */
    val filledFields: List<EditField>
        get() = fields.map { EditField(it.name.trim(), it.value.trim()) }
            .filter { it.name.isNotEmpty() || it.value.isNotEmpty() }

    val dirty: Boolean
        get() = original != null &&
            (displayName != original.displayName || note != originalNote || avatar != null || header != null ||
                filledFields != originalFields || locked != original.locked)

    val canAddField: Boolean get() = fields.size < maxFields
}

/** Profilfeltene som ren tekst: helst fra `source`, ellers med HTML-kodene fjernet. */
private fun plainFields(a: Account): List<EditField> =
    (a.source?.fields ?: a.fields.map { it.copy(value = Html.fromHtml(it.value, Html.FROM_HTML_MODE_COMPACT).toString().trim()) })
        .map { EditField(it.name, it.value) }

/** Bioen som ren tekst: helst fra `source`, ellers HTML-en med kodene fjernet. */
private fun plainNote(a: Account): String =
    a.source?.note ?: Html.fromHtml(a.note, Html.FROM_HTML_MODE_COMPACT).toString().trim()

class EditProfileViewModel : ViewModel() {
    private val _state = MutableStateFlow(EditProfileState())
    val state: StateFlow<EditProfileState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                // verify_credentials gir bio og felt som ren tekst («source»), ikke HTML
                val me = Graph.api.verifyCredentials()
                val max = runCatching { Graph.api.instanceInfo().maxProfileFields }.getOrDefault(4)
                val fields = plainFields(me)
                _state.value = EditProfileState(
                    loading = false, original = me,
                    displayName = me.displayName, note = plainNote(me),
                    fields = fields, maxFields = maxOf(max, fields.size), locked = me.locked,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun setDisplayName(v: String) = _state.update { it.copy(displayName = v) }
    fun setNote(v: String) = _state.update { it.copy(note = v) }
    fun setLocked(v: Boolean) = _state.update { it.copy(locked = v) }
    fun setAvatar(uri: Uri?) = _state.update { it.copy(avatar = uri ?: it.avatar) }
    fun setHeader(uri: Uri?) = _state.update { it.copy(header = uri ?: it.header) }

    fun setFieldName(index: Int, v: String) = changeField(index) { it.copy(name = v) }
    fun setFieldValue(index: Int, v: String) = changeField(index) { it.copy(value = v) }

    private fun changeField(index: Int, change: (EditField) -> EditField) =
        _state.update { s -> s.copy(fields = s.fields.mapIndexed { i, f -> if (i == index) change(f) else f }) }

    fun addField() = _state.update { if (it.canAddField) it.copy(fields = it.fields + EditField()) else it }

    fun removeField(index: Int) = _state.update { s -> s.copy(fields = s.fields.filterIndexed { i, _ -> i != index }) }

    /** Flytter et felt ett hakk opp ([delta] = -1) eller ned (1). */
    fun moveField(index: Int, delta: Int) = _state.update { s ->
        val target = index + delta
        if (target !in s.fields.indices) return@update s
        s.copy(fields = s.fields.toMutableList().apply { add(target, removeAt(index)) })
    }

    fun save() {
        val s = _state.value
        if (s.saving || s.original == null) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                val updated = Graph.api.updateCredentials(
                    Graph.appContext.contentResolver,
                    displayName = s.displayName.trim(),
                    note = s.note.trim(),
                    avatar = s.avatar,
                    header = s.header,
                    fields = s.filledFields.map { it.name to it.value },
                    fieldRows = s.original.fields.size,
                    locked = s.locked.takeIf { it != s.original.locked },
                )
                // Si fra hvis instansen tok imot resten, men ikke dette valget
                Graph.toast(Graph.str(if (updated.locked == s.locked) R.string.edit_profile_saved else R.string.edit_profile_locked_failed))
                _state.update { it.copy(saving = false, saved = updated) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Graph.toast(e.userMessage())
                _state.update { it.copy(saving = false) }
            }
        }
    }
}
