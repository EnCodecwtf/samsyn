# Samsyn

Privat Android-app för att träna ögonens samarbete (samsyn) i en VR-hållare för mobil.

Appen är en vanlig webbläsare. Du öppnar SVT Play, YouTube eller vilken sida som helst och trycker på
**VR-läge**. Då visas sidan i två rutor, en för varje öga, och bilderna glider sakta isär och ihop.
Hjärnan håller ihop dem till en bild, och ögonen tränar på att följa med.

> Det här är ett eget experiment, inte en behandling. Gå till en optiker om du har dubbelseende,
> skelning eller ofta får huvudvärk när du läser.

## Installera på mobilen

1. Öppna **Releases → Senaste versionen** i GitHub-appen eller webbläsaren på mobilen och ladda ner `samsyn.apk`.
2. Öppna filen. Första gången frågar mobilen om du vill tillåta installation från den källan: välj
   **Inställningar → Tillåt från den här källan**.
3. Nya versioner installeras på samma sätt, ovanpå den gamla. Loggen och inställningarna finns kvar.

Varje push till `main` bygger en ny APK automatiskt (`.github/workflows/bygg.yml`).

## Använda

| Gör så här | Så händer det |
| --- | --- |
| **Kalibrera** | Ett kors per öga. Ändra *Bildavstånd* i Inställningar tills du ser ett enda kors. |
| **VR-läge** | Träningen startar. Passet tar 15 minuter som standard. |
| Kort tryck på skärmen eller volymknapp | "Jag ser dubbelt": bilderna går ihop i 2 s och nivån sänks 30 %. |
| 45 s utan tryck | Nivån höjs 10 %, upp till max förskjutning. |
| Håll inne 1 s eller bakåtknappen | Avsluta passet. |
| Röd och blågrön prick | Röd syns bara för vänster öga, blågrön bara för höger. Ser du båda används båda ögonen. |

*Bara videon i VR-läge* (på som standard) gör att videon på sidan fyller hela ögonrutan.

## Så fungerar tekniken

- `StereoWebView` ritar webbsidan till en dold yta (`SurfaceTexture`) i stället för till skärmen.
- `StereoRenderer` (OpenGL ES 2) visar den ytan två gånger, en gång per öga, med förskjutningen åt var sitt håll.
- `OverlayView` ritar det som ska stå still: ramar, prickar, tid och meddelanden, och tar emot tryck.
- `Training.kt` innehåller inställningar, passets logik (nivå, upptrappning) och loggen.

Kopieringsskyddat innehåll (DRM), som vissa köpta filmer, blir svart. Vanliga program på SVT Play och YouTube är inte skyddade.

## Bygga själv

Kräver JDK 17+ och Android SDK (plattform 35).

```
./gradlew assembleDebug
```

APK:n hamnar i `app/build/outputs/apk/debug/`. `signing/samsyn-debug.keystore` är en enkel testnyckel
(lösenord `android`) som gör att alla byggen signeras lika, så att appen kan uppdateras. Den är bara för privat bruk.
