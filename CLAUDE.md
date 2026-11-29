# Samsyn – instruktioner för Claude Code

Privat Android-app (Kotlin, inga extra bibliotek) för samsynsträning i VR-hållare för mobil.
Ägare: El. Han vill ha förklaringar på enkel svenska. Mobil: Xiaomi med Android.
Appen är bara för Els eget bruk och delas inte ut.

## Idén

Inspirerad av Imvi (imvilabs.com): varje öga ser en lite förskjuten bild som glider isär och ihop.
Vi gör det med en inbyggd webbläsare så att SVT Play, YouTube och andra sidor fungerar.

## Fasta regler

- Appen lovar aldrig resultat och kallas aldrig behandling. Säkerhetstexten (optiker, sluta vid smärta, epilepsi) ska finnas kvar.
- Knappen "jag ser dubbelt" måste alltid fungera och alltid sänka belastningen direkt.
- Divergens (utåt) körs med lägre styrka än konvergens.
- Hitta aldrig på siffror eller forskningsresultat.
- Loggen och inställningarna ligger bara på mobilen.

## Bygga

- `./gradlew assembleDebug`. I Claude-molnmiljön: kör med `--max-workers=1`, annars misslyckas nedladdningar ibland.
- GitHub Actions bygger vid varje push och lägger APK:n som releasen `senaste` från `main`.
- Byt aldrig `signing/samsyn-debug.keystore`, då kan El inte uppdatera appen utan att avinstallera den (och tappa loggen).

## Arbetssätt

- Små steg. El testar på mobilen efter varje steg.
- `versionCode` höjs automatiskt via byggnumret på GitHub.
