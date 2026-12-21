# ChatAnonim

Aplikacja webowa klient–serwer do prowadzenia anonimowych spotkań w formie czatu. Prowadzący akceptuje uczestników przed rozpoczęciem spotkania. Docelowo podczas czatu i ankiety uczestnicy występują pod losowymi identyfikatorami, a po pobraniu raportu i potwierdzeniu jego odbioru system usuwa dane zakończonego spotkania.

## Aktualny stan – etap 1 z 8

Zrealizowano konfigurację Maven i Spring Boot, model domenowy, schemat PostgreSQL, role i połączenie JDBC. Na komputerze autora zaliczono 19 testów Java oraz 7 grup testów SQL. Repozytoria, właściwa logika rejestracji, anonimizacji, czatu, ankiet, raportów i automatycznego usuwania danych pozostają do implementacji.

## Technologie

- Java 21 (docelowa wersja w pom.xml), lokalne środowisko JDK 27.
- Spring Boot 4.2.0, Maven Wrapper, JUnit 5.
- PostgreSQL 18.7 (środowisko autora), pgAdmin 4.
- Spring JDBC / JdbcTemplate, sterownik PostgreSQL JDBC.
- PlantUML; planowany frontend HTML/CSS/JavaScript i komunikacja HTTP(S)/WebSocket.

## Struktura

```text
po2026/
├── lab/
└── projekt/
    ├── chatanonim/
    │   ├── pom.xml
    │   ├── mvnw.cmd
    │   └── src/
    │       ├── main/
    │       │   ├── java/agh/chatanonim/
    │       │   │   ├── model/
    │       │   │   ├── repository/
    │       │   │   ├── service/
    │       │   │   ├── web/
    │       │   │   └── ChatanonimApplication.java
    │       │   └── resources/application.properties
    │       └── test/java/agh/chatanonim/
    ├── database/
    │   ├── 01-schema.sql
    │   ├── 02-tests.sql
    │   ├── 03-cleanup.sql
    │   └── 04-permissions.sql
    ├── uml/
    └── README.md
```

Pakiety repository, service i web przygotowano do dalszej implementacji; Git nie przechowuje pustych katalogów.

## Konfiguracja bazy

1. Zainstaluj PostgreSQL i pgAdmin. Domyślny port to 5432.
2. Jako administrator postgres, w bazie postgres, wykonaj osobno:

   ```sql
   CREATE DATABASE chatanonim;
   ```

3. W Query Tool nowej bazy chatanonim wykonaj `database/01-schema.sql`, a następnie `database/04-permissions.sql`. Skrypty są przeznaczone do pierwszej konfiguracji.
4. W pgAdmin ustaw własne hasło roli chatanonim_app: Login/Group Roles → chatanonim_app → Properties → Definition. Nie zapisuj hasła w Git.

| Schemat | Tabela | Dane |
|---|---|---|
| core | meeting | Spotkania |
| registration | registration | E-maile i zgłoszenia |
| session | anonymous_participant | Losowe ID, hashe tokenów, blokady |
| session | message | Pytania i odpowiedzi |
| session | survey | Oceny, komentarze i statusy ankiet |

Raport ma być generowany na żądanie, bez osobnej tabeli. Dane rejestracyjne i sesyjne nie mają bezpośredniego klucza obcego między domenami. Rola aplikacji ma uprawnienia CRUD do istniejących tabel, ale nie jest administratorem ani ich właścicielem.

## Uruchomienie (Windows / PowerShell)

Wymagany jest działający lokalny PostgreSQL i odpowiedni JDK. Docelowy poziom kompilacji to Java 21; nie potwierdzono jeszcze osobnego uruchomienia na JDK 21.

Z katalogu `po2026/projekt/chatanonim` wykonaj:

```powershell
$secret = Read-Host "Haslo PostgreSQL" -AsSecureString
$env:CHATANONIM_DB_PASSWORD = [System.Net.NetworkCredential]::new("", $secret).Password
.\mvnw.cmd spring-boot:run
```

Alternatywnie uruchom w IntelliJ klasę `agh.chatanonim.ChatanonimApplication` z modułu `chatanonim`, ustawiając lokalną zmienną środowiskową `CHATANONIM_DB_PASSWORD`. Nie zapisuj konfiguracji z hasłem jako współdzielonego pliku projektu.

Serwer działa pod `127.0.0.1:8080`, baza pod `jdbc:postgresql://localhost:5432/chatanonim`. Na etapie 1 odpowiedź HTTP 404 dla `/` jest oczekiwana. Dostęp z innych komputerów i HTTPS/WSS będą konfigurowane później.

## Testowanie

SQL: wykonaj cały `database/02-tests.sql` w bazie chatanonim jako postgres. Skrypt przełącza się na rolę aplikacji, tworzy niezależne dane testowe i wycofuje je przez ROLLBACK. Po nieoczekiwanym błędzie wykonaj ROLLBACK w tej samej sesji.

Java: ustaw zmienną hasła jak wyżej, następnie wykonaj w terminalu:

```powershell
.\mvnw.cmd test
```

Test DatabaseConnectionTest wymaga działającej bazy i odczytuje dane bez ich zmiany. Po zakończeniu pracy w terminalu usuń zmienną:

```powershell
Remove-Item Env:CHATANONIM_DB_PASSWORD
Remove-Variable secret
```

`03-cleanup.sql` służy wyłącznie do jednorazowego usuwania starych danych demonstracyjnych autora. Nie wykonuj go na nowej ani produkcyjnej bazie. Domyślny UUID w skrypcie powinien pozostać zerowy. W razie użycia na właściwych danych testowych skrypt wymaga ręcznego COMMIT po sprawdzeniu wyniku albo ROLLBACK.

## Anonimowość i dalsze prace

Docelowa anonimowość dotyczy prowadzącego korzystającego z panelu WWW, nie administratora infrastruktury. Podział schematów i brak bezpośredniego mapowania stanowią fundament, lecz nie gwarantują anonimowości całego systemu. Rola backendu ma dostęp do obu domen. Do wykonania pozostaje bezpieczne wydawanie tokenów, usuwanie mapowania tożsamości przed czatem, autoryzacja HTTP i WebSocket, ochrona logów i testy wycieków. Mała liczba uczestników, korelacja zdarzeń oraz ujawnianie tożsamości w treści wiadomości mogą ograniczyć anonimowość.

Po potwierdzeniu odbioru raportu przez uprawnionego prowadzącego system ma usuwać dane tylko wskazanego zakończonego spotkania w jednej transakcji: survey → message → anonymous_participant → registration → meeting. SQL tego procesu przetestowano; automatyzacja w Javie pozostaje do realizacji. DELETE nie oznacza natychmiastowego fizycznego usunięcia kopii w WAL, logach lub backupach.

Następny etap: DAO / Repository.
