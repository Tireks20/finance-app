# Домашні фінанси — клієнт-серверний застосунок

Сервер: Java 17, Spring Boot 3, Spring Data JPA, Spring Security (JWT, BCrypt), MySQL.
Клієнт: React 18, React Router, Chart.js, Vite.

## Запуск
1. XAMPP: запустіть MySQL. БД `finance_app` створиться автоматично (`createDatabaseIfNotExist=true`), таблиці — через Hibernate.
2. `server/src/main/resources/application.properties`: перевірте порт/логін/пароль MySQL.
3. Сервер: `cd server && mvn spring-boot:run` (порт 8080). Адміністратор: `admin` / `admin123` (змінюється через `app.admin-password`).
4. Клієнт: `cd client && npm install && npm start` → http://localhost:3000 (запити `/api` проксуються на 8080).

## API
| Метод | Шлях | Опис |
|---|---|---|
| POST | /api/auth/register, /api/auth/login | реєстрація / вхід, повертає JWT |
| GET, PUT | /api/profile | профіль, зміна імені/пароля |
| GET, POST, PUT, DELETE | /api/members | члени сім'ї |
| GET, POST, DELETE | /api/income, /api/expenses | доходи, витрати; фільтри `from`, `to`, `memberId`, `category` |
| GET | /api/stats | дані для діаграм (категорії, члени сім'ї, місяці) |
| GET | /api/balance | доходи, витрати, баланс |
| GET, DELETE | /api/admin/families, /api/admin/families/{id}/transactions, /api/admin/tx/{kind}/{id} | лише ADMIN |

## Тести
`cd server`, потім `mvn test` — модульні тести JUnit 5 + Mockito (`FinanceServiceTest`).
