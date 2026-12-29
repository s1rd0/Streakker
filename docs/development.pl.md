[Streakker](../README.pl.md) · [Instrukcja obsługi](guide.pl.md) · [English](development.md) | **Polski**

# Streakker dla programistów

[Budowanie](#budowanie-aplikacji) · [Supabase](#konfiguracja-własnego-projektu-supabase) · [Testy](#testy) · [Synchronizacja](#synchronizacja) · [Płomień i wibracje](#płomień-i-wibracje)

## Budowanie aplikacji

[Opublikowany plik APK](../README.pl.md) obsługuje logowanie e-mailem. Sumę kontrolną SHA-256 znajdziesz w [opisie wydania](https://github.com/s1rd0/Streakker/releases). Domyślna kompilacja z pobranych źródeł działa w trybie gościa. Jeśli chcesz włączyć synchronizację w swojej wersji, przed kompilacją [skonfiguruj Supabase](#konfiguracja-własnego-projektu-supabase).

1. Zainstaluj JDK 17 lub 21, Android SDK Platform 37.0 i Android SDK Build Tools 36.0.0.
2. Ustaw zmienną `ANDROID_HOME` lub dodaj `sdk.dir` do pliku `local.properties` w katalogu głównym projektu.
3. Uruchom dołączony do projektu skrypt w katalogu głównym. Pobierze wymaganą wersję Gradle.

**Windows PowerShell**

```powershell
.\gradlew.bat assembleLocal
```

**macOS lub Linux**

```sh
./gradlew assembleLocal
```

Gotowy plik APK znajdziesz w `app/build/outputs/apk/local/app-local.apk`. Wariant `local` korzysta z optymalizacji R8 i klucza deweloperskiego na Twoim komputerze. Aktualizacja istniejącej instalacji wymaga tego samego klucza, którym podpisano zainstalowaną aplikację. Własna kompilacja zwykle ma inny podpis niż opublikowany plik APK. Wariant `release` wymaga skonfigurowania własnego podpisu przed dystrybucją.

Przy dodawaniu tekstów interfejsu aktualizuj jednocześnie [zasoby angielskie](../app/src/main/res/values/strings.xml) i [polskie](../app/src/main/res/values-pl/strings.xml).

## Kanały aktualizacji

Wysyłaj zmiany na `Master`. [GitHub Actions](../.github/workflows/channels.yml) buduje jeden APK na każdą wysłaną paczkę zmian aplikacji. [Skrypt](../.github/channels/plan.py) liczy commity w głównej linii historii, które zmieniają kod aplikacji, zasoby lub pliki kompilacji. Same poprawki dokumentacji i testów nie wywołują powiadomień.

| Gałąź | Kiedy się zmienia | Testy przed publikacją |
| --- | --- | --- |
| Master | Po każdym wysłaniu zmian | Sprawdzenie reguł wydawania, testy jednostkowe i kompilacja z optymalizacją |
| Nightly | Po co najmniej 3 zmianach od poprzedniego Nightly | Testy Master oraz Android Lint dla wariantu release |
| Stable | Po co najmniej 9 zmianach od poprzedniego Stable | Testy Nightly, Android Lint dla wariantu debug i pełny zestaw testów na emulatorze |

Wydanie Stable trafia też do Nightly i Master. Plik APK jest podpisywany w chronionym środowisku `apk-signing`. Po weryfikacji certyfikatu i opublikowanego pliku GitHub aktualizuje gałęzie z zachowaniem historii.

Stable zaczyna od `1.10.0-alpha.1`. Ustaw zmienną repozytorium `STABLE_STAGE` na `beta`, żeby następne wydanie Stable oznaczyć jako Beta 1. Oba etapy są na GitHubie wydaniami wstępnymi. Wszystkie kanały korzystają ze wspólnej, rosnącej numeracji kompilacji Androida.

Wybierz **Actions → Android channels → Run workflow** dla Master, żeby uruchomić pełne testy bez publikacji. Po poprawce samych testów możesz zaznaczyć `publish_pending`, aby opublikować wersję, która nie ma jeszcze tagu.

## Konfiguracja własnego projektu Supabase

Pomiń tę część, jeśli używasz opublikowanego pliku APK lub wystarcza Ci tryb gościa.

1. Zastosuj [migrację synchronizacji](../supabase/migrations/20261226123500_streakker_sync.sql) w nowym projekcie Supabase.
2. Włącz logowanie e-mailem, rejestrację i potwierdzanie adresu. W **Authentication → Emails → SMTP Settings** podłącz [własny serwer SMTP](https://supabase.com/docs/guides/auth/auth-smtp). W nowych projektach w planie Free [wymaga tego edycja szablonów wiadomości](https://supabase.com/changelog/46599-changes-to-email-template-customisation-on-free-tier).
3. W **Authentication → Emails → Templates** otwórz kolejno **Confirm signup** i **Magic link or OTP**. W obu ustaw temat `Your Streakker sign-in code` i wklej [angielską treść HTML](../supabase/templates/code.en.html). Zachowaj pole `{{ .Token }}`, aby w wiadomości znalazł się [jednorazowy kod](https://supabase.com/docs/guides/auth/auth-email-passwordless). [Polski szablon](../supabase/templates/code.pl.html) możesz wykorzystać we własnym projekcie.
4. Ustaw zmienne środowiskowe `SUPABASE_URL` i `SUPABASE_PUBLISHABLE_KEY` lub dodaj poniższe wpisy do lokalnego pliku `local.properties`. Zastąp przykładowe wartości danymi swojego projektu.

   ```properties
   supabase.url=https://your-project-ref.supabase.co
   supabase.key=sb_publishable_YOUR_PUBLIC_KEY
   ```

5. Zbuduj aplikację, zaloguj się nowym adresem, wyloguj się i ponownie wejdź na to samo konto, aby sprawdzić oba szablony.

W aplikacji na Androida używaj tylko klucza publicznego. Tokeny dostępu, klucze administracyjne i dane SMTP trzymaj poza aplikacją i repozytorium. Git pomija plik `local.properties`.

### Ustawienia SMTP w Brevo

Jeśli korzystasz z [Brevo](https://help.brevo.com/hc/en-us/articles/7924908994450-Send-transactional-emails-using-Brevo-SMTP), wprowadź te wartości w Supabase.

| Ustawienie | Wartość |
| --- | --- |
| Nadawca | [Zweryfikowany adres nadawcy](https://app.brevo.com/senders) i nazwa `Streakker` |
| Serwer | `smtp-relay.brevo.com` |
| Port | `587` |
| Nazwa użytkownika | Wartość z wiersza **Login** w [panelu SMTP Brevo](https://app.brevo.com/settings/keys/smtp). Może być inna niż adres nadawcy. |
| Hasło | Osobny [klucz SMTP Brevo](https://help.brevo.com/hc/en-us/articles/7959631848850-Create-and-manage-your-SMTP-keys) |

<details>
<summary>Problemy z dostarczaniem wiadomości</summary>

Jeśli Supabase przyjęło prośbę o kod, ale wiadomość nie dotarła, sprawdź folder Spam i dziennik wiadomości transakcyjnych Brevo. Brevo wyłącza klucze SMTP po 90 dniach bez udanej wysyłki, również przy opcji **No expiration**.

Jeśli Brevo zgłosi blokadę adresu IP, zajrzyj do [Security → Authorized IPs](https://app.brevo.com/security/authorised_ips). Połączenie wychodzi z usługi Supabase Auth. Sprawdź identyfikator klucza i czas próby w powiadomieniu Brevo, zanim zezwolisz na połączenia ze zweryfikowanego źródła. Dodanie adresu telefonu lub komputera nie pomoże. [Lista dozwolonych adresów IP](https://help.brevo.com/hc/en-us/articles/5740111683858-Authorize-and-block-IP-addresses-for-API-and-SMTP-security) jest wspólna dla kluczy API oraz SMTP.

</details>

## Testy

W katalogu głównym projektu uruchom testy jednostkowe i analizę Android Lint.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

Do testów interfejsu podłącz urządzenie testowe lub emulator z obsługą wibracji i włączoną haptyką systemową.

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

W systemie macOS lub Linux zastąp `.\gradlew.bat` poleceniem `./gradlew`.

- **[Testy osiągnięć](../app/src/test/java/pl/streakker/app/MilestonesTest.kt)** sprawdzają daty zdobycia odznak, przerwy w seriach i scalanie historii. [Testy na urządzeniu](../app/src/androidTest/java/pl/streakker/app/MilestoneDeviceTest.kt) sprawdzają złote i tęczowe kolory, podgląd efektów i odzyskiwanie odznak.
- **Testy interfejsu** używają oddzielnych danych. Sprawdzają rozmiary widżetu, liczniki profili, gesty na kalendarzu, zmianę zakładek, edycję serii, ustawienia haptyki oraz próbę płomienia. Obejmują też wypełnianie kolorem w obu trybach ruchu, przerwanie przytrzymania i blokadę ponownego zaliczenia dnia.
- **[Testy pierwszego logowania](../app/src/androidTest/java/pl/streakker/app/FirstHabitTest.kt)** sprawdzają nadawanie nazwy, wznowienie sesji z historią gościa, kopiowanie po potwierdzeniu, powrót po utracie internetu oraz równoczesne zmiany na drugim urządzeniu. Testy logowania obejmują też powrót z poczty i wpisywanie otrzymanego wcześniej kodu. Testy HTTP korzystają z serwera lokalnego i nie wysyłają poczty.
- **[Testy izolacji kont](../supabase/tests/isolation.sql)** sprawdzają uprawnienia i obsługę wersji danych w transakcji zakończonej wycofaniem zmian.

## Synchronizacja

Streakker zapisuje dane lokalnie od razu. Po zalogowaniu synchronizuje nazwy i zaliczone dni po każdej zmianie, po powrocie do aplikacji, po odzyskaniu połączenia i co minutę, gdy aplikacja jest na ekranie. W **Ustawienia → Konto** możesz sprawdzić stan zapisu, wybrać **Synchronizuj teraz** lub **Wyloguj się** na tym urządzeniu.

Supabase rozdziela dane kont za pomocą reguł dostępu do poszczególnych wierszy (RLS). Przy zapisie serwer sprawdza poprzednią wersję danych. Gdy dwa urządzenia edytują tę samą historię, Streakker łączy zaliczone dni i uwzględnia usunięcia. Jeśli oba urządzenia zmienią nazwę tej samej serii, aplikacja zachowa nazwę już zapisaną na serwerze.

Streakker szyfruje tokeny sesji kluczem z Android Keystore. Kod e-mail przechowuje tylko w pamięci na czas logowania.

## Płomień i wibracje

Przytrzymanie uruchamia jedną ciągłą wibrację. Jeśli puścisz palec przed upływem pięciu sekund, wibracja ustanie. Po wypełnieniu paska wibracja podąża za skokiem płomienia, nawet gdy palec jest już podniesiony.

| Czas od wypełnienia paska | Efekt |
| --- | --- |
| 310 ms | Płomień wyskakuje, a wibracja osiąga największą siłę. |
| 660 ms | W najwyższym punkcie skoku wibracja jest najlżejsza. |
| 1010 ms | Płomień ląduje z cięższym uderzeniem. Zmienia się licznik. |
| 1250 ms i 1360 ms | Dwa krótkie kliknięcia podczas odbicia potwierdzają zaliczenie dnia. |

Opcja **Ustawienia → Ogranicz ruch** zachowuje płynne wypełnianie kolorem z równą krawędzią. Wyłącza iskry, kołysanie, podskoki i animacje przejścia między zakładkami. Przerwanie gestu natychmiast przywraca szarość. Po zaliczeniu od razu pojawia się nowy licznik z krótkim potwierdzeniem.

<details>
<summary>Jak Streakker dopasowuje wibracje do telefonu</summary>

Na telefonach OPPO styl **Systemowy** przekazuje zdarzenia interfejsu przez [systemowy interfejs haptyki Androida](https://developer.android.com/develop/ui/views/haptics/haptics-apis). ColorOS dobiera dostępny efekt O-Haptics. Streakker pozostawia ustawienia systemowe bez zmian.

Na zgodnych urządzeniach OPPO aplikacja sprawdza dostępność `HapticPlayer` i `DynamicEffect`. Te rozszerzenia producenta pozwalają odtworzyć jeden wzór HE ze zmienną siłą i częstotliwością. Ich dostępność zależy od wersji ColorOS. Nie wymagają dodatkowych uprawnień.

W zależności od sprzętu aplikacja może też użyć [obwiedni Androida](https://developer.android.com/develop/ui/views/haptics/custom-haptic-effects), [profilu częstotliwości silnika](https://developer.android.com/reference/android/os/vibrator/VibratorFrequencyProfile) lub sterowania amplitudą. Przy prostym sterowaniu włącz/wyłącz silnik pracuje ze stałą siłą do wyskoku, cichnie w locie i wraca na lądowanie oraz dwa kliknięcia. Na takich telefonach style wibracji interfejsu różnią się czasem trwania i rytmem impulsów.

</details>

<details>
<summary>Jak działa animacja płomienia</summary>

Jetpack Compose rysuje płomień za pomocą animowanych krzywych Béziera. Żółty środek wyprzedza pomarańczowe brzegi. Czubek rozświetla się tuż przed skokiem. Podczas pełnego przytrzymania pojawia się 168 iskier i siedem krótkich rozbłysków. Z każdą sekundą iskier przybywa. Gdy puścisz palec wcześniej, pozostałe iskry unoszą się i gasną, a kolor cofa się w czasie krótszym niż 330 ms.

Ruch palca w obrębie płomienia zmienia kierunek jego końcówki i położenie refleksu. Karty i przyciski reagują w miejscu dotyku. Siła reakcji uwzględnia nacisk, jeśli ekran udostępnia takie dane. Czas przytrzymania odmierza monotoniczny zegar systemu, niezależnie od częstotliwości odświeżania ekranu.

Na Androidzie 13 i nowszym przy włączonym przyspieszeniu sprzętowym [shader AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl) miesza szarość z kolorami rozpalonego płomienia. W pozostałych przypadkach aplikacja używa [gradientu zgodnego ze starszymi urządzeniami](https://developer.android.com/develop/ui/views/graphics/hardware-accel). Podczas przytrzymania, zapłonu i zmiany zakładki Streakker zgłasza [preferencję wysokiej częstotliwości odświeżania](https://developer.android.com/reference/kotlin/androidx/compose/ui/preferredFrameRate.modifier). System dobiera faktyczną częstotliwość. Po zakończeniu ruchu aplikacja wycofuje tę preferencję.

</details>

## Grafiki odznak

Tylko w wariancie `debug` w szczegółach odznaki znajdziesz przycisk **Wypróbuj efekt**. Pozwala sprawdzić animację i haptykę bez zmiany historii serii. W wariantach `local` i `release` animacja pojawia się przy pierwszym osiągnięciu progu dla danego nawyku.

Edytuj [pliki SVG odznak](../app/src/main/badges). Zadanie Gradle `badgeVectors` przekształca je w grafiki wektorowe Androida. Zachowaj nazwy grup w `badge_phoenix.svg`, żeby skrzydła, pióra pokrywowe, tułów i ogon mogły poruszać się niezależnie. [PhoenixFlight](../app/src/main/java/pl/streakker/app/PhoenixFlight.kt) synchronizuje animację, licznik i wibracje.

## Krój pisma

Streakker zawiera krój Plus Jakarta Sans na [licencji SIL Open Font License 1.1](../app/src/main/assets/PlusJakartaSans-OFL.txt).
