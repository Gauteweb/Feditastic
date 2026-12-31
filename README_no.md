# Feditastic

*[English](README.md) · Norsk*

Dette er en Android-klient for Fediverset. Den virker mot plattformer som for eksempel Pleroma Social,
Akkoma, GoToSocial, Mastodon og Pixelfed. Appen har norsk og engelsk grensesnitt.

## Skjermbilder

Her er noen skjermbilder som eksempler på hvordan appen ser ut. Den finnes per nå kun for Android.

![Eksempler](Feditastic_screenshots.jpg)

## Funksjoner

**Lese**
- Innlogging med OAuth på instansens egen side – passordet går aldri via appen.
- Flere brukere, også på ulike instanser. Bytt med «Bytt bruker» på profilsiden.
- Tidslinjer: Hjem, lokal feed, fødererte innlegg og egne lister (velg i «Hjem ▾»).
- Tråder, profiler med profilfelt og bekreftede lenker, og følg/slutt å følge.
- Profilen viser brukerens rolle på instansen (f.eks. admin eller moderator) og merker automatiserte kontoer (boter).
- Rediger egen profil: visningsnavn, bio, profilbilde og toppbilde («Rediger profil» på profilsiden).
  Velg mellom **Alle innlegg** og **Kun media** (brukerens egne innlegg med bilder eller video).
- Lenkeforhåndsvisning, antall svar/delinger/favoritter og «via <app>».
- Egendefinerte emojier fra instansen, avstemninger og varsler med filter for **Alle** eller **Svar**.
  Svar og nevnelser vises i sin helhet i varslene.
- Innlegg som svarer eller nevner deg skiller seg ut med grønn bakgrunn (blå i det grønne temaet).
- Søk etter brukere (`@navn@domene`) og emneknagger. Trykk på #emneknagger og @omtaler for å åpne dem i appen.

**Skrive og samhandle**
- Svar, del, favoritt, bokmerke, kopier lenke og slett eller rediger egne innlegg.
  Dra svardialogen ned for å se teksten i innlegget du svarer på.
- Synlighet, innholdsvarsel, opptil 4 bilder med alt-tekst, Markdown, emoji-velger og språkvalg (nn, nb, en).
- Tegngrensen hentes fra instansen (5000 hvis den ikke oppgir noe).
- Finn igjen bokmerkene og favorittene dine fra profilsiden.
- Se hvem en bruker følger og følges av, og velg om du vil godkjenne følgere selv.
- Godta eller avslå følgeforespørsler øverst i varslene.
- Lag avstemninger med valgfri varighet og ett eller flere svar (ikke på Pixelfed).
- Lagre opptil tre kladder, både av nye innlegg og svar.
- Demp, blokker og rapporter brukere fra ⋮ under et innlegg eller på profilen. Dempede og blokkerte ligger i innstillingene.
- Legg brukere til i lister fra profilen deres.
- Del tekst, lenker, bilder og video fra andre apper: Feditastic dukker opp når du trykker Del, og åpner et nytt innlegg.

**Bilder og video**
- Bilder vises uten beskjæring. Trykk for fullskjerm med alt-tekst, zoom og sveip mellom bilder.
- Video spilles av rett i feeden. Animerte GIF-er spilles av i innlegg, emojier og profilbilder.
- Fanen «Bilder» viser de samme feedene som «Hjem», men bare innlegg med bilder eller video – med
  bildet først og teksten under, som i Pixelfed og Instagram. Flere bilder blas sidelengs.

**Navigasjon**
- Bunnmeny: Hjem · Bilder · Varsler · Søk · Skriv · Profil. Hold inne et ikon for å se hva det heter; hold inne Profil for å bytte bruker.
- Startsiden åpner der du slapp, med en knapp til de nye innleggene øverst.
- Sveip mellom fanene. Dobbelttrykk på en fane for å oppdatere, eller på toppfeltet for å rulle til toppen.

**Chat og annet**
- Chat-ikonet på «Hjem» åpner «Matrix»: [chat.gaute.space](https://chat.gaute.space) i appen – Matrix-klienten
  [Cinny](https://cinny.in) med appens farger. Forbindelsen holdes i live når du bytter faner.
- «Om»-knappen i lokal feed viser instansens «Om»-side, tjenestevilkår eller serverregler.
- Fem fargetemaer i samme stil – Mørk (standard), Grønn, Blå, Lilla og Lys – velges i innstillingene.
- Tannhjulet på «Profil» åpner innstillingene: velg tema, bakgrunn og skriftstørrelse, slå timesoppsummeringen av varsler av eller på, og få en daglig
  dagbokpåminnelse på et valgfritt tidspunkt hvis du ikke har skrevet et nytt innlegg det siste døgnet.
  Dagboknotater kan ha egen synlighet og en fast emneknagg. Tekst bak innholdsvarsler og sensitive bilder/videoer kan vises med en gang.
- ? øverst til høyre på «Hjem» («Bilder» på Pixelfed) åpner en hjelpeside som kort forklarer hver fane.
- ⓘ på «Profil» viser informasjon om appen og lenke til kildekoden.
- Versjonen fra GitHub viser «Oppdatering tilgjengelig» øverst på «Hjem» når det finnes en nyere utgivelse (sjekkes ved oppstart og høyst én gang i døgnet).

### Ikke med (ennå)

Søk i innleggstekst, Pleroma-chat, å sende emoji-reaksjoner, push-varsler og sanntidsstrøm.

## Installere

1. Last ned `Feditastic.apk` fra siden for utgivelser i dette repoet.
2. Tillat installasjon fra ukjente kilder for appen du åpner filen med.
3. Åpne **Feditastic**, skriv inn instansen (f.eks. `social.gaute.space`) og trykk
   **Logg inn**. Godkjenn appen i nettleseren – du sendes automatisk tilbake til appen.

Krever Android 8.0 (API 26) eller nyere.

## Bygge selv

Du trenger JDK 17 eller nyere og Android SDK (plattform 35). Enklest er å åpne mappen i
Android Studio. Fra kommandolinjen:

```bash
echo "sdk.dir=/sti/til/Android/Sdk" > local.properties
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew assembleRelease` gir den lille, optimaliserte APK-en (ca. 2 MB, ikke «debuggable»).
Den er usignert som standard, fordi F-Droid bygger og signerer appen selv. Vil du installere
den rett på mobilen, legg til `signReleaseWithDebugKey=true` i `local.properties`, så signeres
den med debug-nøkkelen. Vil du oppdatere en eksisterende installasjon, må ny APK være signert
med samme nøkkel som den gamle, ellers må du avinstallere først.

## Teknisk

| | |
|---|---|
| Språk / UI | Kotlin, Jetpack Compose (Material 3 med eget tema) |
| Nettverk | OkHttp + kotlinx.serialization |
| Bilder | Coil |
| Navigasjon | Navigation Compose |
| Chat | Android WebView med [Cinny](https://cinny.in) fra chat.gaute.space |
| API | Mastodon-kompatibelt API (`/api/v1/...`), som Pleroma, Akkoma, GoToSocial, Mastodon og Pixelfed støtter |
| Redirect-skjema | `feditastic://oauth` |
| OAuth-scopes | `read write follow push` |
| Pakkenavn | `app.feditastic` (Kotlin-pakke: `app.pleromastisk`) |

Kildekoden ligger i `app/src/main/java/app/pleromastisk/`:

- `data/` – datamodeller, API-klient og lagring av innlogging
- `vm/` – ViewModels (tidslinjer, tråd, profil, varsler, lister, innlogging)
- `ui/` – skjermer, tema (`Theme.kt` har fargene fra Pleroma-temaet) og komponenter

## Personvern

Appen har ingen sporing eller analyse. Den snakker bare med instansen du velger, og henter
bilder og emojier fra adressene instansen oppgir. Tilgangstoken lagres kun lokalt på
enheten, og «Logg ut» sletter det for brukeren du er logget inn som.

Åpner du chatten, lastes Cinny fra chat.gaute.space, og den snakker med Matrix-tjeneren du
logger inn på der (som standard norge.chat). Innloggingen i chatten lagres i appens egen
nettleserlagring på enheten og er uavhengig av Fediverse-innloggingen.

## Lisens

Copyright © 2026 Gaute Holmin

Feditastic er fri programvare, lisensiert under
[**GNU General Public License versjon 3 eller senere (GPL-3.0-or-later)**](https://www.gnu.org/licenses/gpl-3.0.html).
Fullstendig tekst ligger i [`LICENSE`](LICENSE).

I praksis betyr det:

- ✅ Du kan bruke, kopiere, endre og dele appen og koden, også kommersielt.
- ✅ Deler du appen eller en endret versjon av den, må du gjøre **kildekoden tilgjengelig
  under samme lisens** (GPL-3.0-or-later), og beholde opphavsrettsmerknadene.
- ❌ Du kan **ikke** lage en lukket versjon av appen eller koden og distribuere den.

Programmet leveres **uten noen form for garanti**, se avsnitt 15 og 16 i lisensen.

**Bakgrunnsbildet** (`app/src/main/res/drawable-nodpi/bakgrunn.jpg`) er tatt av
Gaute Holmin og er lisensiert under den samme lisensen som resten av appen (GPL-3.0-or-later).

**Chatten** er [Cinny](https://cinny.in) ([kildekode](https://github.com/cinnyapp/cinny)),
en Matrix-klient laget av Ajay Bura og bidragsyterne til Cinny-prosjektet, lisensiert under
AGPL-3.0. Cinny er ikke en del av appen: den kjører på chat.gaute.space og vises i appen,
som legger på egne farger.

Tredjepartsbiblioteker (Jetpack Compose, OkHttp, Coil, kotlinx.serialization m.fl.) er
Apache-2.0-lisensiert og følger sine egne vilkår.
