# Streakker 1.8

[Pobierz APK / Download APK](https://github.com/s1rd0/Streakker/releases/download/v1.8/Streakker-1.8.apk) · Android 8.0+ · [Informacje o wydaniu / Release notes](https://github.com/s1rd0/Streakker/releases/tag/v1.8)

Streakker to aplikacja na Androida do śledzenia codziennych nawyków. Działa po polsku i angielsku. Każda seria ma własny płomień, licznik, rekord i kalendarz. Tryb gościa działa offline. Opcjonalne konto e-mail pozwala synchronizować serie przez Supabase.

Streakker tracks daily habits in English and Polish. Hold the flame for five seconds to log a day. Use guest mode offline or sign in with an email code to sync your streaks across devices.

![Sześć klatek animacji zapalania płomienia. Kolor wędruje od podstawy do czubka, a iskier stopniowo przybywa.](docs/plomien.webp)

## Pierwsze użycie

1. Przesuń ekran w górę lub dotknij strzałki. Wybierz **Wejdź jako gość** lub **Zaloguj się e-mailem**.
2. Jeśli masz już serię gościa i logujesz się na puste konto, wybierz **Zapisz na koncie**. Jeśli zaczynasz od zera, wpisz nazwę pierwszej serii lub wybierz podpowiedź i dotknij **Utwórz serię**. W zakładce **Serie** przycisk `…` otwiera edycję, a `+` dodaje kolejną serię.
3. Na ekranie **Start** przytrzymaj szary płomień przez `5 s`. Pomarańczowy kolor wędruje od podstawy do czubka w rytmie paska. Jeśli puścisz wcześniej, wibracja ustanie od razu, a kolor i pasek szybko się cofną. Możesz natychmiast spróbować ponownie. Każde dotknięcie rozpoczyna pełne odliczanie. Zsunięcie palca, drugi dotyk i przełączenie aplikacji również przerywają gest.
4. Gdy pasek się wypełni, możesz puścić palec. Dotknij kalendarza albo dat u góry ekranu, aby zobaczyć historię. Przytrzymanie kalendarza blokuje wyłącznie zmianę zakładki. Płomień i iskry nadal się poruszają.
5. Zmieniaj zakładki stuknięciem, przeciągnięciem palca po dolnym pasku lub przesunięciem strony w bok. Na ekranie startowym zacznij przesuwanie poza płomieniem.
6. Wybierz **Ustawienia → Haptyka → Próba płomienia**, aby sprawdzić przejście z `1` na `2` dni. **Spróbuj ponownie** przywraca w próbie dzień pierwszy. Próba nie zmienia historii ani nie trafia do chmury.

## Język aplikacji

W **Ustawienia → Język aplikacji** wybierz **Język telefonu**, **Polski** lub **English**. W angielskim interfejsie tę samą opcję znajdziesz w **Settings → App language**. Domyślnie Streakker korzysta z preferencji telefonu. Jeśli żaden z obsługiwanych języków nie pasuje, używa angielskiego.

Wybór dotyczy tego urządzenia. Obejmuje ekrany aplikacji, kalendarz, komunikaty logowania i opisy dla czytnika ekranu, w tym opis licznika w widżecie. Nazwy serii zachowują pisownię nadaną przez użytkownika.

Przy pierwszym i każdym kolejnym logowaniu Supabase wysyła [wiadomość po angielsku](supabase/templates/code.en.html) z tematem `Your Streakker sign-in code`, niezależnie od języka aplikacji. [Polski szablon](supabase/templates/code.pl.html) jest dostępny dla osób konfigurujących własny serwer.

Na Androidzie od wersji `13` język można też wybrać w [systemowych ustawieniach aplikacji](https://developer.android.com/guide/topics/resources/app-languages). Przy dodawaniu tekstów edytuj jednocześnie [zasoby angielskie](app/src/main/res/values/strings.xml) i [polskie](app/src/main/res/values-pl/strings.xml).

## Liczenie i zapis

Każdy nawyk można zaliczyć raz na lokalną datę telefonu. Po północy płomień ponownie jest szary, a wczorajsza seria nadal widoczna. Gdy brakuje zaliczenia przez cały dzień, na ekranie Start pojawia się „Brak serii”. Rekord i historia pozostają zapisane. Licznik pokazuje długość serii, np. „1 dzień z rzędu”, „2 dni z rzędu”, „21 dni z rzędu” i „101 dni z rzędu”.

**Gość** zachowuje lokalną historię z poprzednich wersji. Zainstaluj aktualizację na obecnej aplikacji, bez odinstalowywania. Tryb gościa nie kontaktuje się z serwerem. Usunięcie aplikacji albo wyczyszczenie jej danych usuwa lokalną historię i niezapisane w chmurze zmiany.

**Konto** ma oddzielną historię. Wybierz **Ustawienia → Tryb gościa → Zaloguj się e-mailem** i wpisz kod z wiadomości. Aplikacja najpierw sprawdzi, czy na koncie są już serie.

- Jeśli konto jest puste, a na telefonie masz serię gościa, zobaczysz jej nazwę i licznik. Sprawdź adres e-mail i dotknij **Zapisz na koncie**. Dopiero wtedy Streakker skopiuje wszystkie serie gościa wraz z historią. Na tym telefonie zachowa wybór aktywnej serii oraz ustawienia haptyki i ruchu. Oryginały pozostaną w trybie gościa jako niezależna kopia.
- Jeśli wolisz osobną historię, wybierz **Zacznij z nową serią**. Strzałka wstecz z ekranu wyboru pozwala wrócić do trybu gościa bez kopiowania.
- Jeśli konto ma już własne serie, aplikacja od razu je otworzy. W **Ustawienia → Konto → Skopiuj serie gościa** możesz później dołączyć dane z telefonu. Ta operacja łączy daty serii o tej samej nazwie i pozostawia oryginały w trybie gościa.

Jeśli wersja `1.6` po zalogowaniu pyta o nazwę pierwszej serii, zainstaluj aktualizację na obecnej aplikacji i ponownie otwórz Streakker z dostępem do internetu. Przy aktywnej sesji nie trzeba wpisywać kolejnego kodu. Jeśli nazwa została już zapisana, skorzystaj z opcji kopiowania w ustawieniach konta.

Zapis lokalny odbywa się natychmiast. Aplikacja synchronizuje nazwy i dni serii po zmianie, po powrocie do aplikacji, po odzyskaniu połączenia oraz co minutę, gdy jest na ekranie. Po pracy offline sprawdź stan w **Ustawienia → Konto**. Możesz tam także ponowić synchronizację albo wylogować to urządzenie. Wybór serii oraz ustawienia ruchu i haptyki pozostają lokalne.

Serwer rozdziela dane kont przez RLS. Zapis sprawdza poprzednią rewizję dokumentu. Przy równoczesnej edycji aplikacja łączy zaliczone dni, respektuje usunięcia i przy dwóch zmianach tej samej nazwy zachowuje nazwę już zapisaną na serwerze. Tokeny sesji są szyfrowane kluczem z Android Keystore. Kod e-mail pozostaje tylko w pamięci na czas logowania.

## Licznik na pulpicie

Na Androidzie rozmiarem zwykłej ikony zarządza ekran główny. W ColorOS przeciągnięcie rogu samej ikony zmienia wielkość znaku. Do wyświetlania danych służy osobny [widżet Androida](https://developer.android.com/develop/ui/views/appwidgets/layouts).

1. Przytrzymaj ikonę Streakkera i wybierz **Dodaj licznik serii**, jeśli launcher pokazuje skróty. Ten sam ekran otwiera **Ustawienia → Ikona serii**.
2. Wybierz jasny wariant monochromatyczny lub pomarańczowy płomień na ciemnym tle. Dotknij **Dodaj na ekran główny** i potwierdź w systemie. Możesz też wybrać **Widżety → Streakker → Ikona serii** w menu pulpitu.
3. Przytrzymaj nowy widżet i przeciągnij krawędź lub róg. W rozmiarze `1×1` widać sam płomień. W rozmiarze `2×1` licznik pojawia się obok, a przy `1×2` i `2×2` pod płomieniem. Dokładne wymiary pól i sposób zmiany rozmiaru zależą od launchera.

Dotknięcie widżetu otwiera Start. Widżet śledzi ostatnio wybraną serię na urządzeniu. Nie pokazuje nazwy nawyku ani adresu konta. Wylogowanie usuwa liczbę. Odświeżanie reaguje na zmianę serii, zapis dnia, synchronizację, zmianę strefy i daty. Nocne odświeżenie nie wybudza telefonu i może się opóźnić, gdy urządzenie śpi.

## Animacja i haptyka

Płomień powstaje z animowanych krzywych Béziera rysowanych w Jetpack Compose. Podstawa nabiera koloru jako pierwsza. Żółty środek wyprzedza boczne języki ognia, a czubek rozświetla się tuż przed skokiem. W ciągu pięciu sekund pojawia się `168` iskier i siedem krótkich rozbłysków. Po puszczeniu palca iskry unoszą się dalej i gasną, a kolor cofa się w czasie do `330 ms`. Przerwanie nie zmienia historii serii.

Na Androidzie `13` i nowszym przy włączonym przyspieszeniu sprzętowym [shader AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl) miesza szarość z kolorami rozpalonego płomienia. W pozostałych przypadkach aplikacja stosuje miękki gradient zgodny z [ograniczeniami starszych wersji Androida](https://developer.android.com/develop/ui/views/graphics/hardware-accel). **Ogranicz ruch** zachowuje płynne wypełnianie kolorem z równą krawędzią, wyłącza iskry, kołysanie, skok oraz animowane przejścia zakładek. Po przerwaniu gestu przywraca szarość od razu.

Poruszanie palcem w obrębie płomienia zmienia kierunek jego końcówki i położenie refleksu. Karty i przyciski uginają się w miejscu dotyku. Siła reakcji uwzględnia nacisk, jeśli ekran udostępnia takie dane. Czas przytrzymania wynika z monotonicznego zegara systemu, niezależnie od częstotliwości odświeżania ekranu.

Podczas gestu, zapłonu i zmiany karty aplikacja zgłasza [preferencję wysokiej częstotliwości odświeżania](https://developer.android.com/reference/kotlin/androidx/compose/ui/preferredFrameRate.modifier). System dobiera faktyczną częstotliwość. Po zakończeniu ruchu aplikacja wycofuje tę preferencję.

Wybierz **Ustawienia → Haptyka**, aby otworzyć osobny ekran wibracji. Znajdziesz tam główny przełącznik, trzy poziomy siły oraz **Styl wibracji**. Pod listą stylów możesz porównać efekty zakładki, zapisu i zapłonu.

Dotknij **Wibracje płomienia**, aby odtworzyć krótką próbkę. **Próba płomienia** pozwala przećwiczyć cały gest, również przy wyłączonych wibracjach. Po próbie przycisk Wstecz prowadzi do haptyki, a po kolejnym naciśnięciu do ustawień.

| Styl | Charakter |
| --- | --- |
| Systemowy | Reakcje interfejsu zgodne z ustawieniami telefonu. Siłę płomienia można regulować na urządzeniach, które na to pozwalają. |
| Precyzyjny | Krótki, ostry impuls |
| Sprężysty | Uderzenie z lżejszym odbiciem |
| Miękki | Łagodne narastanie i wygaszenie |
| Głęboki | Cięższe uderzenie z niższą ostrością |
| Pulsujący | Dwa uderzenia w rytmie serca |

Na OPPO styl **Systemowy** przekazuje zdarzenia interfejsu do ColorOS przez [systemowy interfejs haptyki Androida](https://developer.android.com/develop/ui/views/haptics/haptics-apis). To telefon wybiera efekt dostępny w danej wersji O-Haptics. Streakker nie zmienia ustawień wibracji w systemie. Wyłącz **Wibracje interfejsu**, jeśli chcesz czuć tylko płomień i świadomie uruchamiane próbki. Główny przełącznik **Wibracje w aplikacji** wycisza także te efekty.

W czasie przytrzymania aplikacja odtwarza jeden przebieg. Puszczenie przed upływem `5 s` przerywa gest i wibrację. Po zaliczeniu, także gdy palec jest już podniesiony, sterowanie podąża za lotem ognia.

| Czas od zaliczenia | Efekt |
| --- | --- |
| `310 ms` | Wyskok i szczyt siły |
| `660 ms` | Najlżejszy punkt lotu |
| `1010 ms` | Ciężkie lądowanie i zmiana liczby dni |
| `1250 ms` i `1360 ms` | Dwa krótkie kliknięcia podczas odbicia |

Gdy działa **Ogranicz ruch**, po przytrzymaniu pojawia się od razu nowy licznik z krótkim potwierdzeniem.

Na zgodnych OPPO z ColorOS aplikacja sprawdza dostępność odtwarzacza `HapticPlayer` i efektów `DynamicEffect`. Wysyła jeden wzór HE z krzywą siły i częstotliwości. To rozszerzenie producenta jest poza standardowym SDK Androida. Aktualizacja ColorOS może zmienić jego dostępność. Aplikacja nie zmienia ustawień telefonu i nie wymaga dodatkowych uprawnień.

Jeśli odtwarzacz jest niedostępny, Streakker korzysta z [obwiedni Androida](https://developer.android.com/develop/ui/views/haptics/custom-haptic-effects), [profilu częstotliwości](https://developer.android.com/reference/android/os/vibrator/VibratorFrequencyProfile) lub sterowania amplitudą, zależnie od sprzętu. Przy prostym sterowaniu włącz/wyłącz silnik pracuje ciągle do wyskoku, cichnie w locie i wraca na lądowanie oraz dwa kliknięcia. W tym przypadku style interfejsu różnią się czasem trwania i rytmem impulsów.

## Konfiguracja własnego projektu Supabase

1. Zastosuj [migrację SQL](supabase/migrations/20261226123500_streakker_sync.sql) w nowym projekcie.
2. Włącz logowanie e-mailem, potwierdzanie adresu i możliwość rejestracji. Podłącz [własny SMTP](https://supabase.com/docs/guides/auth/auth-smtp) w **Authentication → Emails → SMTP Settings**. W nowych projektach Free [wymaga tego edycja szablonów](https://supabase.com/changelog/46599-changes-to-email-template-customisation-on-free-tier). Dla [Brevo](https://help.brevo.com/hc/en-us/articles/7924908994450-Send-transactional-emails-using-Brevo-SMTP) użyj zweryfikowanego adresu nadawcy, nazwy `Streakker`, serwera `smtp-relay.brevo.com`, portu `587`, loginu SMTP z panelu Brevo i osobnego klucza SMTP w polu hasła.
3. W **Authentication → Emails → Templates** umieść [treść wiadomości](supabase/templates/code.en.html) z polem `{{ .Token }}` w **Confirm signup** i **Magic link or OTP**. W obu ustaw temat `Your Streakker sign-in code`. Sprawdź pierwsze logowanie oraz powrót na to samo konto po wylogowaniu. Szczegóły opisuje [dokumentacja kodów Supabase](https://supabase.com/docs/guides/auth/auth-email-passwordless).
4. Przy kompilowaniu ze źródeł ustaw `SUPABASE_URL` i `SUPABASE_PUBLISHABLE_KEY` w środowisku lub dodaj poniższe właściwości do lokalnego pliku `local.properties`. Bez nich kompilacja pozwala korzystać z trybu gościa.

```properties
supabase.url=https://IDENTYFIKATOR_PROJEKTU.supabase.co
supabase.key=sb_publishable_KLUCZ_PUBLICZNY
```

W aplikacji używaj wyłącznie klucza publicznego. Klucze administracyjne, hasła i dane SMTP pozostają po stronie serwera. Archiwum źródłowe pomija `local.properties`.

## Budowanie

Projekt wymaga JDK `17` lub `21`, Android SDK Platform `37.0` i Build Tools `36.0.0`. Wskaż katalog SDK w `local.properties` jako `sdk.dir` lub ustaw zmienną `ANDROID_HOME`. Wersję Gradle pobiera dołączony wrapper.

```powershell
.\gradlew.bat assembleLocal
```

Wynikiem jest `app/build/outputs/apk/local/app-local.apk` dla Androida `8.0` lub nowszego. Wariant `local` korzysta z optymalizacji R8 i lokalnego klucza deweloperskiego Androida. Do aktualizowania istniejącej instalacji z zachowaniem historii potrzebny jest ten sam klucz. Wariant `release` wymaga własnego podpisu przed dystrybucją.

## Testy

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
.\gradlew.bat connectedDebugAndroidTest
```

Drugie polecenie wymaga emulatora lub urządzenia testowego z obsługą wibracji oraz włączoną haptyką systemową. Testy interfejsu używają oddzielnych danych. Obejmują zmianę rozmiaru widżetu, rozdzielenie liczników profili, blokadę gestów na kalendarzu przy trwającej animacji, wygląd licznika, wypełnianie płomienia kolorem w obu trybach ruchu, przerwanie gestu, blokadę po zaliczeniu, próbę płomienia, wybór haptyki, zmianę zakładek, nadawanie nazwy, powrót z poczty, logowanie wcześniej otrzymanym kodem i edycję serii.

[Testy pierwszego logowania](app/src/androidTest/java/pl/streakker/app/FirstHabitTest.kt) sprawdzają też wybór serii gościa po wznowieniu sesji, kopiowanie historii, brak zapisu bez potwierdzenia, wznowienie po utracie internetu i równoczesny zapis na drugim urządzeniu. Testy HTTP działają na serwerze lokalnym. Testy logowania nie wysyłają poczty. [Test izolacji kont](supabase/tests/isolation.sql) sprawdza uprawnienia i rewizje w transakcji zakończonej wycofaniem zmian.

Krój Plus Jakarta Sans jest dołączony na [licencji SIL OFL 1.1](app/src/main/assets/PlusJakartaSans-OFL.txt).
