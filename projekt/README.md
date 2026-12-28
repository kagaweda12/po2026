# ChatAnonim

ChatAnonim to aplikacja klient–serwer do prowadzenia anonimowych spotkań. Prowadzący zatwierdza zgłoszenia przed startem. W trakcie czatu ma widzieć jedynie pseudonim i losowy numer uczestnika.

## Jak zacząć pracę nad etapami 5 i 6

1. Przygotuj JDK 21, lokalny PostgreSQL i Mailpit. Użyj dołączonego Maven Wrappera. Komendy PowerShell wykonuj w `projekt/chatanonim`.
2. Na nowym komputerze wykonaj instrukcję PostgreSQL poniżej. Jeśli masz już obie bazy, sprawdź migracje i uprawnienia przed uruchomieniem.
3. Uruchom testy i serwer według sekcji [Testy i uruchomienie](#testy-i-uruchomienie-w-powershell). Do pracy lokalnej wystarczą własne hasło bazy i Mailpit. Klucz Brevo i certyfikat innej osoby są zbędne.
4. Do prób używaj fikcyjnych danych. Mailpit przechowuje wiadomości z tokenami. Po testach usuń je z lokalnej skrzynki.

## Etap 3 z 8 — rejestracja i anonimowy dostęp

Serwer korzysta z Javy 21, Spring Boot 4.2.0, Spring JDBC i PostgreSQL. Repozytoria obsługują spotkania, zgłoszenia, anonimowych uczestników, wiadomości i ankiety.

Tokeny dostarcza `EmailTokenDeliveryService`. Przy uruchamianiu wybierz profile `smtp,mailpit` do pracy lokalnej lub `smtp,brevo` do wysyłki zewnętrznej. Bez mechanizmu wysyłki nie można rozpocząć spotkania z zaakceptowanymi uczestnikami.

### Jak rozpoczyna się spotkanie

1. Prowadzący tworzy spotkanie w stanie `REGISTRATION`. Uczestnicy zgłaszają adresy w domenach `agh.edu.pl` lub `student.agh.edu.pl`. Serwer sprawdza format i domenę. Potwierdzenie własności skrzynki wymaga osobnego mechanizmu.
2. Prowadzący akceptuje lub odrzuca zgłoszenia. Przy starcie `MeetingStartService` blokuje wiersz spotkania na czas transakcji i sprawdza identyfikator prowadzącego, status, obecność zaakceptowanych zgłoszeń i dostępność wysyłki.
3. Serwer losuje kolejność zaakceptowanych zgłoszeń. Każdy uczestnik otrzymuje losowy numer unikalny w spotkaniu i token dostępu. W tabeli uczestników serwer zapisuje skrót tokenu.
4. Po wszystkich wywołaniach wysyłki zakończonych bez wyjątku serwer usuwa wszystkie zgłoszenia tego spotkania, także odrzucone i oczekujące. Zmienia status na `CHAT` i zatwierdza transakcję. Rejestracja jest zamknięta.

Błąd wysyłki wycofuje zmiany w bazie. Zgłoszenia pozostają dostępne do ponownej próby. Prowadzący musi ponownie uruchomić start. Wycofanie transakcji nie cofnie już wysłanych e-maili. Tokeny z wycofanej próby nie mają ważnego wpisu w bazie.

## Etap 4 z 8 — czat i moderacja

W stanie `CHAT` uczestnik podaje token, a serwer ustala jego anonimowy numer. Uczestnik może zadać pytanie i odczytać historię spotkania. Prowadzący może też wysłać ogłoszenie lub wielokrotnie odpowiedzieć na pytanie uczestnika z tego samego spotkania. Treść po usunięciu skrajnych białych znaków musi mieć od 1 do 2000 znaków według Java String.length().

| Parametr | Domyślnie | Zastosowanie |
| --- | ---: | --- |
| `chat.max-message-length` | 2000 | Limit treści dla obu ról |
| `chat.max-messages` | 3 | Liczba pytań uczestnika w oknie czasowym |
| `chat.time-window-seconds` | 60 | Długość okna w sekundach |

Czwarte pytanie w tym samym oknie powoduje blokadę `SPAM` w danym spotkaniu. Serwer odrzuca pytanie i zachowuje wcześniejsze wiadomości. Wyjątek `SpamDetectedException` nie wycofuje blokady. Upływ 60 sekund nie odblokowuje uczestnika. Limit częstotliwości nie obejmuje prowadzącego.

Blokada ręczna ma powód `MANUAL`. Wartość `UNKNOWN` oznacza starszą blokadę bez zapisanego powodu. Kolejna próba blokady zachowuje pierwszy powód. Zablokowany uczestnik traci dostęp do historii i wysyłania pytań.

Historia jest sortowana według `created_at`, a przy takim samym czasie według `message_order`. Odczyt używa blokady współdzielonej wiersza spotkania. Wysłanie pytania i zakończenie czatu wymagają blokady wyłącznej. Po wywołaniu `endChat` przez właściciela stan zmienia się na `SURVEY`. Odczyt i zapis czatu są wtedy zamknięte.

- [Klasy obsługujące czat](uml/06-diagram-klas-etap4.puml)
- [Przebieg wysyłania pytania](uml/07-antyspam.puml)

## Struktura projektu

- [chatanonim](chatanonim/) — moduł Maven, kod serwera i testy.
- [database](database/) — schemat, uprawnienia, testy SQL i ustawienia prywatności.
- [uml](uml/) — diagramy PlantUML, w tym diagram usług i sekwencja rozpoczęcia spotkania.

## Pierwsza konfiguracja PostgreSQL

Poniższe kroki dotyczą nowej instalacji. W pgAdmin jako administrator wykonaj każde polecenie osobno w bazie administracyjnej.

```sql
CREATE DATABASE chatanonim;
CREATE DATABASE chatanonim_test;
```

1. W każdej z nowych baz wykonaj [01-schema.sql](database/01-schema.sql).
2. W bazie `chatanonim` wykonaj [04-permissions.sql](database/04-permissions.sql). Ustaw hasło roli `chatanonim_app` w pgAdmin w ustawieniach roli. Rola jest wspólna dla baz w tej samej instancji PostgreSQL.
3. W bazie `chatanonim_test` wykonaj poniższe polecenie, a następnie fragment skryptu 04 od `GRANT USAGE ON SCHEMA core, registration, session` do końca. Pomiń tworzenie roli i nadanie połączenia do bazy głównej.

   ```sql
   GRANT CONNECT ON DATABASE chatanonim_test TO chatanonim_app;
   ```

4. Wyłącznie w bazie `chatanonim_test` wykonaj [05-test-cleanup.sql](database/05-test-cleanup.sql). Funkcja usuwa dane pomocnicze z testu wycofania transakcji.
5. Wykonaj raz [06-privacy-settings.sql](database/06-privacy-settings.sql) dla obu baz. Ustawienia obowiązują dla nowych połączeń roli aplikacji.

Spring nie tworzy tabel automatycznie. Skrypt `03-cleanup.sql` służy do usuwania starych danych demonstracyjnych. Pomiń go podczas instalacji.

### Aktualizacja starszej bazy

Skrypty 07–10 dotyczą starszych instalacji. Sprawdź osobno stan obu baz. Jeśli aktualny schemat i uprawnienia z plików 01 i 04 zawierają już te zmiany, pomiń migracje.

1. `07-message-host-support.sql` umożliwia ogłoszenia prowadzącego.
2. `08-message-indexes.sql` dodaje kolejność wiadomości i indeksy historii oraz antyspamu. Skrypt wymaga pustej tabeli wiadomości. Jeśli zawiera dane, przerwij aktualizację i przygotuj migrację zachowującą historię.
3. `09-participant-block-reason.sql` dodaje powód blokady i aktualizuje uprawnienia. W tabeli uczestników rola aplikacji może zmieniać tylko `blocked` i `block_reason`.
4. [10-host-accounts.sql](database/10-host-accounts.sql) wykonaj po nadaniu uprawnień roli tylko w bazie, w której brakuje tabeli `core.host_account`. Sprawdź to poleceniem `SELECT to_regclass('core.host_account');`. Nowy schemat 01 już zawiera tę tabelę.

### Konto prowadzącego

Do ręcznego logowania potrzebne jest aktywne konto w bazie `chatanonim`. Administrator tworzy rekord w `core.host_account` z nowym UUID, unikalnym loginem, skrótem BCrypt hasła (koszt 12) i `enabled=true`. Login ma 3–64 znaki i może zawierać małe litery angielskie, cyfry, kropki, myślniki i podkreślenia. Aplikacja ma tylko prawo odczytu kont. Nie umieszczaj hasła ani skrótu w repozytorium.

## Testy i uruchomienie w PowerShell

Otwórz terminal w katalogu `po2026/projekt/chatanonim`. Upewnij się, że PostgreSQL działa lokalnie na porcie 5432. Podaj hasło roli aplikacji tylko dla bieżącej sesji terminala.

```powershell
$secret = Read-Host "Hasło PostgreSQL" -AsSecureString
$env:CHATANONIM_DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secret).Password
.\mvnw.cmd clean test
```

Profil `test` wskazuje na `chatanonim_test` i sprawdza nazwę bazy przy otwieraniu połączenia. Oczekiwany wynik Maven to `BUILD SUCCESS`. Testy SQL z [02-tests.sql](database/02-tests.sql) można wykonać osobno w bazie testowej jako administrator. Skrypt kończy się wycofaniem transakcji.

Uruchom [Mailpit](https://mailpit.axllent.org/docs/install/docker/) lokalnie z portem SMTP 1025 i panelem pod [127.0.0.1:8025](http://127.0.0.1:8025). Jeśli masz Docker Desktop i nie masz jeszcze uruchomionego Mailpita, w osobnym terminalu możesz użyć poniższej komendy.

```powershell
docker run --rm -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit
```

W terminalu z ustawionym hasłem bazy uruchom serwer.

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=smtp,mailpit"
```

Serwer nasłuchuje na `127.0.0.1:8080` i korzysta z bazy `chatanonim`. Po zatrzymaniu serwera klawiszami Ctrl+C usuń zmienne.

```powershell
Remove-Item Env:CHATANONIM_DB_PASSWORD
Remove-Variable secret
```

## Granice anonimowości

Schemat `core` przechowuje spotkania. Schemat `registration` zawiera adresy e-mail, a `session` zawiera anonimowych uczestników, wiadomości i ankiety. Obie domeny wskazują na spotkanie. Baza nie przechowuje bezpośredniego powiązania adresu z numerem uczestnika.

Rola aplikacji może odczytywać i dodawać rekordy w pięciu tabelach. Może zmieniać wybrane pola i usuwać zgłoszenia. Prowadzący nie powinien otrzymać danych logowania tej roli.

Usunięcie zgłoszeń dotyczy aktywnych tabel. Osobnej kontroli wymagają kopie zapasowe, logi oraz dane dostawcy poczty. Nie należy zapisywać jawnych tokenów ani adresów uczestników w logach.

## Poczta zewnętrzna i HTTPS

Profil `brevo` wymaga zmiennych `CHATANONIM_SMTP_USERNAME`, `CHATANONIM_SMTP_PASSWORD` (klucz SMTP) oraz `CHATANONIM_MAIL_FROM` (zweryfikowany nadawca). Używaj go tylko do uzgodnionych wysyłek. Nie łącz profili `mailpit` i `brevo`. Nie zapisuj sekretów w Git.

Opcjonalny profil `https` korzysta z lokalnego certyfikatu. Wygeneruj go raz na swoim komputerze, jeśli plik jeszcze nie istnieje. Podaj własne hasło, a następnie wpisz je ponownie do zmiennej bieżącej sesji.

```powershell
New-Item -ItemType Directory -Force "$HOME\.chatanonim"
keytool -genkeypair -alias chatanonim -keyalg RSA -keysize 3072 -storetype PKCS12 -keystore "$HOME\.chatanonim\chatanonim.p12" -validity 365 -dname "CN=localhost,OU=Development,O=ChatAnonim,C=PL" -ext "SAN=dns:localhost,ip:127.0.0.1"
$sslSecret = Read-Host "Hasło magazynu certyfikatu" -AsSecureString
$env:CHATANONIM_SSL_PASSWORD = [System.Net.NetworkCredential]::new("", $sslSecret).Password
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=https,smtp,mailpit"
```

W tym trybie klient używa `https://127.0.0.1:8443` i `wss://127.0.0.1:8443`. Do magazynu zaufania klienta zaimportuj publiczny certyfikat wyeksportowany poniższą komendą. Zachowaj weryfikację nazwy hosta. Plik serwera `chatanonim.p12` zawiera klucz prywatny i pozostaje poza repozytorium.

```powershell
keytool -exportcert -alias chatanonim -keystore "$HOME\.chatanonim\chatanonim.p12" -storepass:env CHATANONIM_SSL_PASSWORD -file "$HOME\.chatanonim\chatanonim.cer"
```

## Etap 5 – ankiety i raport

Obsługa ankiet jest już częściowo dostępna. Zacznij od kontrolerów `SurveyController` i `HostSurveyController` oraz ich testów. Sprawdź scenariusze oddania jednego głosu, pominięcia ankiety, zakończenia spotkania i przygotowania raportu. Raport nie powinien łączyć adresów e-mail z anonimowymi numerami.

| Operacja | Metoda i ścieżka |
| --- | --- |
| Zakończenie czatu | `POST /api/host/meetings/{meetingId}/end-chat` |
| Oddanie głosu | `POST /api/meetings/{meetingId}/survey/submit` |
| Pominięcie ankiety | `POST /api/meetings/{meetingId}/survey/skip` |
| Postęp ankiety | `GET /api/host/meetings/{meetingId}/survey/progress` |
| Wyniki | `GET /api/host/meetings/{meetingId}/survey/results` |
| Zakończenie spotkania | `POST /api/host/meetings/{meetingId}/finish` |

## Etap 6 – klient GUI

- Lokalnie używaj `http://127.0.0.1:8080` i `ws://127.0.0.1:8080`. Przy włączonym HTTPS przełącz oba adresy na szyfrowane.
- Prowadzący pobiera `GET /api/auth/csrf`, zachowuje ciasteczka i wysyła formularz do `POST /api/auth/login` z nagłówkiem wskazanym przez `headerName` oraz wartością `token`. Po logowaniu pobierz świeży CSRF. Tożsamość sprawdzisz przez `GET /api/auth/me`.
- Uczestnik podaje identyfikator spotkania i token z Mailpita. Przekazuj token w nagłówku `Authorization: Bearer <token>`. Nie zapisuj go w URL ani w logach.
- WebSocket uczestnika używa `/ws/meetings/{meetingId}`, a prowadzącego `/ws/host/meetings/{meetingId}` z ciasteczkiem sesji. Pytania wysyłaj przez REST na `POST /api/meetings/{meetingId}/messages`. Zdarzenia odbieraj przez WebSocket.
- Przykładową kolejność wywołań znajdziesz w [ChatWebSocketIntegrationTest.java](chatanonim/src/test/java/agh/chatanonim/websocket/ChatWebSocketIntegrationTest.java). Sprawdź odbiór wiadomości, blokadę, zakończenie czatu i przejście do ankiety.
