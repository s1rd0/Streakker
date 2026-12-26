<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/streakker-dark.svg">
    <img src="docs/streakker-light.svg" width="460" alt="Streakker">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/s1rd0/Streakker/releases/download/v1.8/Streakker-1.8.apk"><img src="https://img.shields.io/badge/Pobierz-APK-CC4B0C" alt="Pobierz APK Streakkera 1.8"></a>
  <a href="https://github.com/s1rd0/Streakker/releases/latest"><img src="https://img.shields.io/github/v/release/s1rd0/Streakker?label=Wydanie&amp;color=0969DA&amp;logo=github&amp;logoColor=white" alt="Najnowsze wydanie i suma SHA-256"></a>
  <a href="#budowanie-aplikacji"><img src="https://img.shields.io/badge/Android-8.0%2B-228043?logo=android&amp;logoColor=white" alt="Android 8.0 lub nowszy"></a>
  <a href="#haptyka"><img src="https://img.shields.io/badge/Haptyka-6_styl%C3%B3w-7750BD" alt="Haptyka · 6 stylów"></a>
  <a href="#widżet-na-ekranie-głównym"><img src="https://img.shields.io/badge/Wid%C5%BCet-4_rozmiary-BD3975" alt="Widżet · 4 rozmiary"></a>
  <a href="#konto-i-synchronizacja"><img src="https://img.shields.io/badge/Synchronizacja-Supabase-087B65?logo=supabase&amp;logoColor=white" alt="Synchronizacja przez Supabase"></a>
</p>

<p align="center">
  <a href="README.md">English</a> &nbsp;|&nbsp; <strong>Polski</strong>
</p>

<p align="center">
  Przytrzymaj płomień przez pięć sekund, aby zaliczyć dzień.<br>
  Śledź nawyki offline lub zaloguj się e-mailem, aby synchronizować serie między urządzeniami.
</p>

<p align="center">
  <a href="#pierwsze-kroki">Pierwsze kroki</a> ·
  <a href="#konto-i-synchronizacja">Konto i synchronizacja</a> ·
  <a href="#widżet-na-ekranie-głównym">Widżet</a> ·
  <a href="#haptyka">Haptyka</a> ·
  <a href="#budowanie-aplikacji">Budowanie aplikacji</a> ·
  <a href="#testy">Testy</a>
</p>

## Pierwsze kroki

Każdy nawyk ma własny płomień, licznik serii, rekord i kalendarz.

1. Przesuń ekran powitalny w górę lub dotknij strzałki. Wybierz **Wejdź jako gość**, żeby zapisywać dane na tym urządzeniu, lub **Zaloguj się e-mailem**, żeby synchronizować je między urządzeniami.
2. Wpisz nazwę nowej serii lub wybierz jedną z podpowiedzi i dotknij **Utwórz serię**. Jeśli masz już serie gościa, możesz [skopiować je na konto](#konto-i-synchronizacja).
3. Na ekranie **Start** przytrzymaj szary płomień, aż pasek się wypełni. Płomień stopniowo zmienia kolor na pomarańczowy od dołu do góry. Gdy pasek będzie pełny, możesz puścić palec. Płomień podskoczy, a przy lądowaniu zmieni się licznik.
4. Dotknij kalendarza lub daty u góry ekranu **Start**, żeby zobaczyć historię. W zakładce **Serie** przycisk `+` dodaje kolejny nawyk, a `…` otwiera edycję.

**Wypróbuj gest bez zaliczania dnia.** Wybierz **Ustawienia → Haptyka → Próba płomienia**. Po pełnym przytrzymaniu licznik przejdzie z dnia 1 na dzień 2. Przycisk **Spróbuj ponownie** przywróci pierwszy dzień. Próba działa także przy wyłączonych wibracjach. Nie zmienia historii na urządzeniu ani na koncie.

### Gesty i liczenie dni

- **Przerwanie gestu.** Unieś palec wcześniej, zsuń go z płomienia, dotknij ekranu drugim palcem lub przełącz aplikację. Wibracja ustanie od razu. Kolor i pasek szybko się cofną. Możesz natychmiast rozpocząć nowe pięciosekundowe przytrzymanie.
- **Zmiana zakładki.** Dotknij dolnego paska, przeciągnij po nim palcem lub przesuń stronę w bok. Na ekranie **Start** zacznij przesuwanie poza płomieniem. Przytrzymanie kalendarza blokuje wyłącznie zmianę zakładki. Płomień i iskry nadal się poruszają.
- **Jeden wpis dziennie.** Każdy nawyk można zaliczyć raz na lokalną datę telefonu. Po północy płomień znów jest szary, a wczorajsza seria nadal widoczna. Jeśli pominiesz cały dzień, na ekranie **Start** pojawi się **Brak serii**. Rekord i historia zostaną zachowane.

### Język

W **Ustawienia → Język aplikacji** wybierz **Język telefonu**, **Polski** lub **English**. Domyślnie Streakker korzysta z preferencji telefonu. Jeśli żaden z obsługiwanych języków nie pasuje, używa angielskiego. Na Androidzie 13 i nowszym język możesz też wybrać w [systemowych ustawieniach aplikacji](https://developer.android.com/guide/topics/resources/app-languages).

Wybór dotyczy tego urządzenia. Obejmuje kalendarz, komunikaty logowania oraz opisy aplikacji i widżetu dla czytnika ekranu. Nazwy serii zachowują oryginalną pisownię.

Przy pierwszym i każdym kolejnym logowaniu otrzymasz [wiadomość po angielsku](supabase/templates/code.en.html) z tematem `Your Streakker sign-in code`. [Polski szablon](supabase/templates/code.pl.html) jest dostępny dla osób konfigurujących własny projekt Supabase.

## Konto i synchronizacja

**Tryb gościa** działa offline i zapisuje historię na urządzeniu. Żeby ją zachować, zainstaluj aktualizację na obecnej aplikacji. Odinstalowanie Streakkera lub wyczyszczenie jego danych usuwa historię gościa oraz zmiany, których aplikacja nie zdążyła zsynchronizować.

**Konto** ma oddzielną historię. Wybierz **Ustawienia → Tryb gościa → Zaloguj się e-mailem**, wpisz adres i użyj jednorazowego kodu z wiadomości. Streakker sprawdzi zawartość konta, zanim poprosi o utworzenie serii.

| Sytuacja | Co zrobić |
| --- | --- |
| Konto jest puste, a na urządzeniu są serie gościa | Sprawdź adres e-mail i podgląd serii. Dotknij **Zapisz na koncie**, aby skopiować wszystkie serie wraz z historią. |
| Chcesz zacząć od zera na pustym koncie | Wybierz **Zacznij z nową serią**. Strzałka wstecz pozwala wrócić do trybu gościa bez kopiowania. |
| Na koncie są już serie | Streakker otworzy je automatycznie. Jeśli masz nowe dane gościa do przeniesienia, wybierz **Ustawienia → Konto → Skopiuj serie gościa** i potwierdź przyciskiem **Skopiuj serie**. Aplikacja połączy zaliczone dni serii o tych samych nazwach. |

Oryginały pozostają w trybie gościa. Od tej chwili możesz niezależnie edytować serie gościa i serie na koncie. Wybór aktywnej serii oraz ustawienia ruchu i haptyki pozostają na tym urządzeniu.

**Aktualizacja z wersji 1.6.** Jeśli po zalogowaniu aplikacja prosiła o nazwę pierwszej serii, zainstaluj aktualizację na obecnej aplikacji i otwórz Streakker z dostępem do internetu. Przy aktywnej sesji nie trzeba wpisywać kolejnego kodu. Jeśli nowa seria już powstała, skorzystaj z opcji **Skopiuj serie gościa** w ustawieniach konta.

### Kiedy aplikacja synchronizuje zmiany

Streakker zapisuje dane lokalnie od razu. Po zalogowaniu synchronizuje nazwy i zaliczone dni po każdej zmianie, po powrocie do aplikacji, po odzyskaniu połączenia i co minutę, gdy aplikacja jest na ekranie. W **Ustawienia → Konto** możesz sprawdzić stan zapisu, wybrać **Synchronizuj teraz** lub **Wyloguj się** na tym urządzeniu.

Supabase rozdziela dane kont za pomocą reguł dostępu do poszczególnych wierszy (RLS). Przy zapisie serwer sprawdza poprzednią wersję danych. Gdy dwa urządzenia edytują tę samą historię, Streakker łączy zaliczone dni i uwzględnia usunięcia. Jeśli oba urządzenia zmienią nazwę tej samej serii, aplikacja zachowa nazwę już zapisaną na serwerze.

Streakker szyfruje tokeny sesji kluczem z Android Keystore. Kod e-mail przechowuje tylko w pamięci na czas logowania.

## Widżet na ekranie głównym

W ColorOS powiększenie zwykłej ikony aplikacji zmienia rozmiar płomienia. Żeby zobaczyć liczbę dni, dodaj [widżet Androida](https://developer.android.com/develop/ui/views/appwidgets/layouts).

1. Otwórz **Ustawienia → Ikona serii** lub przytrzymaj ikonę aplikacji i wybierz **Dodaj licznik serii**. Niektóre ekrany główne pokazują krótszą nazwę **Dodaj licznik**.
2. Włącz opcję **Monochromatyczna**, aby wybrać jasne tło, lub wyłącz ją, aby zobaczyć pomarańczowy płomień na ciemnym tle. Dotknij **Dodaj na ekran główny** i potwierdź. Możesz też wybrać **Widżety → Streakker → Ikona serii** w menu pulpitu.
3. Przytrzymaj widżet i przeciągnij krawędź lub róg. Dostępne rozmiary i uchwyty zależą od aplikacji ekranu głównego.

| Rozmiar | Układ |
| --- | --- |
| 1 × 1 | Sam płomień |
| 2 × 1 | Licznik obok płomienia |
| 1 × 2 | Licznik pod płomieniem |
| 2 × 2 | Większy płomień z licznikiem pod spodem |

Dotknięcie widżetu otwiera ekran **Start**. Widżet pokazuje ostatnio wybraną serię na tym urządzeniu. Nazwa nawyku i adres konta pozostają ukryte. Po wylogowaniu liczba znika.

Widżet odświeża się po zmianie serii, zaliczeniu dnia, synchronizacji oraz zmianie daty lub strefy czasowej. W nocy odświeżenie może poczekać do wybudzenia telefonu.

## Haptyka

Otwórz **Ustawienia → Haptyka**. Wybierz siłę wibracji **Delikatna**, **Średnia** lub **Mocna**. Następnie otwórz **Styl wibracji** i porównaj próbki **Zakładka**, **Zapis** i **Zapłon** przy tych samych ustawieniach.

| Styl | Odczucie |
| --- | --- |
| Systemowy | Telefon dobiera reakcje przycisków i zakładek. Na zgodnych urządzeniach możesz osobno regulować siłę wibracji płomienia. |
| Precyzyjny | Jeden krótki, wyraźny klik |
| Sprężysty | Uderzenie z lżejszym odbiciem |
| Miękki | Łagodne narastanie i wygaszenie |
| Głęboki | Niski, cięższy akcent |
| Pulsujący | Dwa uderzenia w rytmie serca |

Dotknij **Wibracje płomienia**, aby odtworzyć krótką próbkę, lub **Próba płomienia**, aby sprawdzić pełny pięciosekundowy gest. Po próbie przycisk **Wstecz** prowadzi do haptyki, a po kolejnym naciśnięciu do ustawień.

Wyłącz **Wibracje interfejsu**, jeśli chcesz czuć tylko płomień i wybrane próbki. Główny przełącznik **Wibracje w aplikacji** wycisza wszystkie wibracje Streakkera.

### Jak wibruje płomień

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

## Budowanie aplikacji

[Plik APK Streakkera 1.8](https://github.com/s1rd0/Streakker/releases/download/v1.8/Streakker-1.8.apk) obsługuje logowanie e-mailem. Sumę kontrolną SHA-256 znajdziesz w [opisie wydania](https://github.com/s1rd0/Streakker/releases/tag/v1.8). Domyślna kompilacja z pobranych źródeł działa w trybie gościa. Jeśli chcesz włączyć synchronizację w swojej wersji, przed kompilacją [skonfiguruj Supabase](#konfiguracja-własnego-projektu-supabase).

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

Przy dodawaniu tekstów interfejsu aktualizuj jednocześnie [zasoby angielskie](app/src/main/res/values/strings.xml) i [polskie](app/src/main/res/values-pl/strings.xml).

## Konfiguracja własnego projektu Supabase

Pomiń tę część, jeśli używasz opublikowanego pliku APK lub wystarcza Ci tryb gościa.

1. Zastosuj [migrację synchronizacji](supabase/migrations/20261226123500_streakker_sync.sql) w nowym projekcie Supabase. W projekcie Streakker ta migracja działa od wersji 1.1.
2. Włącz logowanie e-mailem, rejestrację i potwierdzanie adresu. W **Authentication → Emails → SMTP Settings** podłącz [własny serwer SMTP](https://supabase.com/docs/guides/auth/auth-smtp). W nowych projektach w planie Free [wymaga tego edycja szablonów wiadomości](https://supabase.com/changelog/46599-changes-to-email-template-customisation-on-free-tier).
3. W **Authentication → Emails → Templates** otwórz kolejno **Confirm signup** i **Magic link or OTP**. W obu ustaw temat `Your Streakker sign-in code` i wklej [angielską treść HTML](supabase/templates/code.en.html). Zachowaj pole `{{ .Token }}`, aby w wiadomości znalazł się [jednorazowy kod](https://supabase.com/docs/guides/auth/auth-email-passwordless).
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

- **Testy interfejsu** używają oddzielnych danych. Sprawdzają rozmiary widżetu, liczniki profili, gesty na kalendarzu, zmianę zakładek, edycję serii, ustawienia haptyki oraz próbę płomienia. Obejmują też wypełnianie kolorem w obu trybach ruchu, przerwanie przytrzymania i blokadę ponownego zaliczenia dnia.
- **[Testy pierwszego logowania](app/src/androidTest/java/pl/streakker/app/FirstHabitTest.kt)** sprawdzają nadawanie nazwy, wznowienie sesji z historią gościa, kopiowanie po potwierdzeniu, powrót po utracie internetu oraz równoczesne zmiany na drugim urządzeniu. Testy logowania obejmują też powrót z poczty i wpisywanie otrzymanego wcześniej kodu. Testy HTTP korzystają z serwera lokalnego i nie wysyłają poczty.
- **[Testy izolacji kont](supabase/tests/isolation.sql)** sprawdzają uprawnienia i obsługę wersji danych w transakcji zakończonej wycofaniem zmian.

## Krój pisma

Streakker zawiera krój Plus Jakarta Sans na [licencji SIL Open Font License 1.1](app/src/main/assets/PlusJakartaSans-OFL.txt).
