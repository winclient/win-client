# WIN Client – mod wizualny (Fabric, Minecraft 1.21.4 i 1.21.11)

Mod **tylko wizualny** (client-side). Jeden wspólny kod, dwa moduły budujące: `v1_21_4` i `v1_21_11`.

## Budowanie (jedna komenda)

Wymagania: **Java 21** (JDK) i internet (Gradle sam pobierze Minecrafta i Fabrica).

- Windows: dwuklik na `build.bat`
- Linux / macOS: `./build.sh`

Gotowe pliki `win-client-1.0.0+1.21.4.jar` i `win-client-1.0.0+1.21.11.jar` pojawią się w folderze `dist/`.
Każdy jar wrzucasz do `.minecraft/mods/` wraz z **Fabric Loader** i **Fabric API** (w wersji pasującej do gry).

Budowanie jednej wersji: `cd v1_21_11 && ./gradlew build` (jar w `v1_21_11/build/libs/`).
Uruchomienie do testów: `./gradlew runClient`.

## Sterowanie

| Klawisz | Działanie |
|---|---|
| Prawy Shift | menu WIN (zmienisz w Klient > Ustawienia klienta) |
| K | czat AI |
| C (trzymaj) | zoom |
| V | oglądanie noża (animacja inspect) |
| M / N | pauza / następny utwór |

## Muzyka i teksty

Folder: `.minecraft/win_client/music/`

1. Wrzuć `Artysta - Tytuł.mp3` i obok `Artysta - Tytuł.lrc` (tekst z czasami `[mm:ss.xx]`).
2. W menu: **HUD > Muzyka i teksty** – włącz moduł (gra pierwszy utwór) albo wpisz nazwę/link w polu „Utwór”.
3. Link musi prowadzić **bezpośrednio do pliku .mp3** (nie do YouTube/Spotify). Opcjonalnie podaj link do `.lrc`.
4. Brak mp3 = tryb „tylko tekst” (zegar), przykład w `examples/Demo - WIN Client.lrc`.

Animacje tekstu: pop, zanikanie, wsuwanie, maszyna, fala, zoom + podświetlanie karaoke.

## Co jest w środku

- **Tryby wyglądu:** Glass, Normal oraz Christmas (przyciski na dole menu). Zaokrąglenie rogów ustawiasz suwakiem.
- **Atmosfera:** zorza polarna, nastrój (poświata + winieta), burza.
- **Świat:** cząsteczki (świetliki, sakura, śnieg, gwiazdy, magia, iskry), Christmas (śnieg, girlanda, czapka, melodia).
- **Encje:** efekty zabójstw (anioł, czarna dziura, meteor, runy, piorun) z dźwiękiem i błyskiem, efekty trafień, ESP (obrys), pety, dekoracje postaci (aureola, korona, skrzydła, orbita, ślad), animowany karambit / motylek (szkło, stal, sam obrys).
- **HUD:** znak wodny, informacje, klawisze + CPS, pancerz, mikstury, odtwarzacz muzyki.
- **Kamera:** zoom, kinowe pasy.
- **Klient:** dźwięki (menu, chodzenie, skok, bicie), ekran startowy, język PL/EN, wbudowane AI.
- **Ekran startowy:** postać z koroną i nożem na obracającej się planecie. Multiplayer – postać skacze w dół, Singleplayer – wyjmuje perłę z kieszeni i rzuca ją do przodu.
- **Podgląd** animowany każdego efektu w menu.

## AI

Polecenia lokalne działają bez internetu: `włącz aurora`, `wyłącz hud i włącz pety`, `tryb glass`, `tryb christmas`, `kolor fiolet`, `język en`, `zagraj nazwa`, `pomoc`.
Pozostałe pytania trafiają do modelu: w menu wpisz klucz API (Anthropic albo API zgodne z OpenAI). Klucz jest zapisany jawnie w `config/win_client.json` – nie udostępniaj tego pliku.

## Ograniczenia (świadome)

- Nóż jest rysowany na ekranie (HUD) przy trzymaniu miecza, nie podmienia modelu 3D w ręce (vanilla miecz nadal widać).
- Zorza i burza to nakładki na ekran (pozycja zależy od kąta patrzenia), nie zmiana renderu nieba.
- Pety to lokalne encje klienta, widoczne tylko u Ciebie. Skrzydła/aureola/korona to cząsteczki.
- ESP pokazuje obrys tylko encji w linii wzroku (bez wallhacka).
