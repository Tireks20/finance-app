package org.finance;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import org.finance.Model.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Бізнес-логіка: акаунти, сім'ї, члени сім'ї, доходи/витрати, статистика, адміністрування. */
@Service
public class FinanceService {
    private final Repos.Users users; private final Repos.Families_ families; private final Repos.Members members;
    private final Repos.IncomeRepo income; private final Repos.ExpensesRepo expenses;
    private final PasswordEncoder enc; private final Security.JwtService jwt;

    public FinanceService(Repos.Users u, Repos.Families_ f, Repos.Members m, Repos.IncomeRepo i,
                          Repos.ExpensesRepo e, PasswordEncoder enc, Security.JwtService jwt) {
        users = u; families = f; members = m; income = i; expenses = e; this.enc = enc; this.jwt = jwt;
    }

    private static ResponseStatusException bad(String msg) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg); }

    // ---------- автентифікація та профіль ----------
    @Transactional
    public Map<String, Object> register(String username, String password, String familyCode) {
        if (username == null || username.isBlank() || password == null || password.length() < 6)
            throw bad("Ім'я обов'язкове, пароль - щонайменше 6 символів");
        if (users.findByUsername(username).isPresent()) throw bad("Користувач уже існує");
        Families fam;
        if (familyCode == null || familyCode.isBlank()) {
            fam = new Families();
            fam.setCode(UUID.randomUUID().toString().substring(0, 6).toUpperCase());
            fam = families.save(fam);
        } else {
            fam = families.findByCode(familyCode.trim()).orElseThrow(() -> bad("Сім'ю з таким кодом не знайдено"));
        }
        UserData u = new UserData();
        u.setUsername(username); u.setPassword(enc.encode(password)); u.setFamilyCode(fam.getCode());
        users.save(u);
        FamilyMembers m = new FamilyMembers();
        m.setFamily(fam); m.setName(username); m.setRole("Учасник"); m.setColor("#6366f1"); m.setUsername(username);
        members.save(m);
        return session(u);
    }

    public Map<String, Object> login(String username, String password) {
        UserData u = users.findByUsername(username).orElseThrow(() -> bad("Невірне ім'я або пароль"));
        if (!enc.matches(password, u.getPassword())) throw bad("Невірне ім'я або пароль");
        return session(u);
    }

    private Map<String, Object> session(UserData u) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("token", jwt.create(u.getUsername(), u.getRole()));
        r.put("username", u.getUsername()); r.put("role", u.getRole());
        r.put("familyCode", u.getFamilyCode() == null ? "" : u.getFamilyCode());
        return r;
    }

    private UserData user(String username) {
        return users.findByUsername(username).orElseThrow(() -> bad("Користувача не знайдено"));
    }

    public Map<String, Object> profile(String username) {
        UserData u = user(username);
        return Map.of("username", u.getUsername(), "role", u.getRole(), "familyCode", u.getFamilyCode() == null ? "" : u.getFamilyCode());
    }

    /** Зміна імені та/або пароля; повертає нову сесію (токен містить ім'я користувача). */
    @Transactional
    public Map<String, Object> updateProfile(String username, String newName, String newPassword) {
        UserData u = user(username);
        if (newName != null && !newName.isBlank() && !newName.equals(username)) {
            if (users.findByUsername(newName).isPresent()) throw bad("Це ім'я вже зайняте");
            u.setUsername(newName);
        }
        if (newPassword != null && !newPassword.isBlank()) {
            if (newPassword.length() < 6) throw bad("Пароль - щонайменше 6 символів");
            u.setPassword(enc.encode(newPassword));
        }
        users.save(u);
        return session(u);
    }

    // ---------- сім'я та її члени ----------
    private Families familyOf(String username) {
        UserData u = user(username);
        if (u.getFamilyCode() == null) throw bad("Користувач не належить до сім'ї");
        return families.findByCode(u.getFamilyCode()).orElseThrow(() -> bad("Сім'ю не знайдено"));
    }

    private FamilyMembers memberOf(String username, Integer id) {
        FamilyMembers m = members.findById(id).orElseThrow(() -> bad("Члена сім'ї не знайдено"));
        if (!m.getFamily().getId().equals(familyOf(username).getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return m;
    }

    public List<FamilyMembers> members(String username) { return members.findByFamily_Id(familyOf(username).getId()); }

    /** Створює акаунт (логін + власний пароль) для члена сім'ї; без логіна використовується ім'я. */
    private void createAccount(FamilyMembers m, String login, String password) {
        String l = (login == null || login.isBlank()) ? m.getName() : login.trim();
        if (password == null || password.length() < 6) throw bad("Пароль - щонайменше 6 символів");
        if (users.findByUsername(l).isPresent()) throw bad("Логін «" + l + "» уже зайнятий");
        UserData u = new UserData();
        u.setUsername(l); u.setPassword(enc.encode(password)); u.setFamilyCode(m.getFamily().getCode());
        users.save(u);
        m.setUsername(l);
    }

    @Transactional
    public FamilyMembers addMember(String username, String name, String role, String color, String icon,
                                   String login, String password) {
        if (name == null || name.isBlank()) throw bad("Вкажіть ім'я");
        FamilyMembers m = new FamilyMembers();
        m.setFamily(familyOf(username)); m.setName(name); m.setRole(role); m.setColor(color); m.setIcon(icon);
        if (password != null && !password.isBlank()) createAccount(m, login, password);
        return members.save(m);
    }

    /** Редагування члена сім'ї; якщо передано пароль - змінює його або створює акаунт, якщо його ще немає. */
    @Transactional
    public FamilyMembers updateMember(String username, Integer id, String name, String role, String color, String icon,
                                      String login, String password) {
        FamilyMembers m = memberOf(username, id);
        if (name != null && !name.isBlank()) m.setName(name);
        if (role != null) m.setRole(role);
        if (color != null) m.setColor(color);
        if (icon != null) m.setIcon(icon);
        if (password != null && !password.isBlank()) {
            if (m.getUsername() == null) createAccount(m, login, password);
            else {
                if (password.length() < 6) throw bad("Пароль - щонайменше 6 символів");
                users.findByUsername(m.getUsername()).ifPresent(u -> { u.setPassword(enc.encode(password)); users.save(u); });
            }
        }
        return members.save(m);
    }

    /** Видалення члена сім'ї каскадно видаляє його доходи/витрати та його акаунт. */
    @Transactional
    public void deleteMember(String username, Integer id) {
        FamilyMembers m = memberOf(username, id);
        if (username.equals(m.getUsername())) throw bad("Не можна видалити власний акаунт");
        if (m.getUsername() != null) users.findByUsername(m.getUsername()).ifPresent(users::delete);
        members.delete(m);
    }

    // ---------- доходи та витрати ----------
    private static <T extends Tx> List<T> filter(List<T> in, LocalDate from, LocalDate to, Integer memberId, String category) {
        return in.stream()
                .filter(t -> from == null || !t.getDate().toLocalDate().isBefore(from))
                .filter(t -> to == null || !t.getDate().toLocalDate().isAfter(to))
                .filter(t -> memberId == null || t.getMember().getId().equals(memberId))
                .filter(t -> category == null || category.isBlank() || category.equals(t.getCategory()))
                .collect(Collectors.toList());
    }

    public List<? extends Tx> list(String kind, String username, LocalDate from, LocalDate to, Integer memberId, String category) {
        Integer fid = familyOf(username).getId();
        if (kind.equals("income")) return filter(income.findByMember_Family_IdOrderByDateDesc(fid), from, to, memberId, category);
        return filter(expenses.findByMember_Family_IdOrderByDateDesc(fid), from, to, memberId, category);
    }

    public Tx add(String kind, String username, Integer memberId, double amount, String category,
                  String description, LocalDateTime date) {
        if (amount <= 0) throw bad("Сума має бути додатною");
        if (memberId == null) throw bad("Оберіть члена сім'ї");
        FamilyMembers m = memberOf(username, memberId);
        Tx t = kind.equals("income") ? new Income() : new Expenses();
        t.setMember(m); t.setAmount(amount); t.setCategory(category); t.setDescription(description);
        if (date != null) t.setDate(date);
        if (t instanceof Income i) return income.save(i);
        return expenses.save((Expenses) t);
    }

    public void delete(String kind, String username, Integer id) {
        Integer fid = familyOf(username).getId();
        Tx t = kind.equals("income") ? income.findById(id).orElse(null) : expenses.findById(id).orElse(null);
        if (t == null) throw bad("Запис не знайдено");
        if (!t.getMember().getFamily().getId().equals(fid)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (kind.equals("income")) income.deleteById(id); else expenses.deleteById(id);
    }

    /** Баланс B = сума доходів - сума витрат (формула 2.1 у пояснювальній записці). */
    public Map<String, Object> balance(String username) {
        double in = list("income", username, null, null, null, null).stream().mapToDouble(Tx::getAmount).sum();
        double out = list("expenses", username, null, null, null, null).stream().mapToDouble(Tx::getAmount).sum();
        return Map.of("income", in, "expenses", out, "balance", in - out);
    }

    private static String cat(Tx t) { return t.getCategory() == null || t.getCategory().isBlank() ? "Без категорії" : t.getCategory(); }

    /** Дані для діаграм: за категоріями, за членами сім'ї (доходи/витрати) та по місяцях. */
    public Map<String, Object> stats(String username, LocalDate from, LocalDate to) {
        Integer fid = familyOf(username).getId();
        List<Income> in = filter(income.findByMember_Family_IdOrderByDateDesc(fid), from, to, null, null);
        List<Expenses> out = filter(expenses.findByMember_Family_IdOrderByDateDesc(fid), from, to, null, null);
        Map<String, Double> incCat = new TreeMap<>(), expCat = new TreeMap<>();
        Map<String, double[]> byMember = new LinkedHashMap<>(), monthly = new TreeMap<>();
        for (Tx t : in) {
            incCat.merge(cat(t), t.getAmount(), Double::sum);
            byMember.computeIfAbsent(t.getMember().getName(), k -> new double[2])[0] += t.getAmount();
            monthly.computeIfAbsent(YearMonth.from(t.getDate()).toString(), k -> new double[2])[0] += t.getAmount();
        }
        for (Tx t : out) {
            expCat.merge(cat(t), t.getAmount(), Double::sum);
            byMember.computeIfAbsent(t.getMember().getName(), k -> new double[2])[1] += t.getAmount();
            monthly.computeIfAbsent(YearMonth.from(t.getDate()).toString(), k -> new double[2])[1] += t.getAmount();
        }
        return Map.of("incomeByCategory", incCat, "expensesByCategory", expCat, "byMember", byMember, "monthly", monthly);
    }

    // ---------- адміністратор ----------
    public List<Map<String, Object>> allFamilies() {
        List<Map<String, Object>> r = new ArrayList<>();
        for (Families f : families.findAll())
            r.add(Map.of("id", f.getId(), "code", f.getCode(), "createdAt", f.getCreatedAt().toString(),
                    "members", f.getMembers().size(), "users", users.findByFamilyCode(f.getCode()).size()));
        return r;
    }

    private static Map<String, Object> row(String kind, Tx t) {
        return Map.of("kind", kind, "id", t.getId(), "member", t.getMember().getName(),
                "family", t.getMember().getFamily().getCode(), "familyId", t.getMember().getFamily().getId(),
                "amount", t.getAmount(), "description", t.getDescription() == null ? "" : t.getDescription(),
                "category", t.getCategory() == null ? "" : t.getCategory(), "date", t.getDate().toString());
    }

    public List<Map<String, Object>> familyTransactions(Integer familyId) {
        return allTransactions().stream().filter(r -> r.get("familyId").equals(familyId)).collect(Collectors.toList());
    }

    /** Усі транзакції всіх сімей (для адміністратора). */
    public List<Map<String, Object>> allTransactions() {
        List<Map<String, Object>> r = new ArrayList<>();
        income.findAll().forEach(t -> r.add(row("income", t)));
        expenses.findAll().forEach(t -> r.add(row("expenses", t)));
        r.sort((a, b) -> b.get("date").toString().compareTo(a.get("date").toString()));
        return r;
    }

    /** Редагування будь-якої транзакції адміністратором. */
    @Transactional
    public Map<String, Object> adminUpdateTx(String kind, Integer id, double amount, String category,
                                             String description, LocalDateTime date) {
        if (amount <= 0) throw bad("Сума має бути додатною");
        Tx t = kind.equals("income") ? income.findById(id).orElse(null) : expenses.findById(id).orElse(null);
        if (t == null) throw bad("Запис не знайдено");
        t.setAmount(amount); t.setCategory(category); t.setDescription(description);
        if (date != null) t.setDate(date);
        if (t instanceof Income i) income.save(i); else expenses.save((Expenses) t);
        return row(kind, t);
    }

    public void adminDeleteTx(String kind, Integer id) {
        if (kind.equals("income")) income.deleteById(id); else expenses.deleteById(id);
    }

    /** Видалення сім'ї каскадно видаляє членів сім'ї та всі їхні доходи і витрати. */
    @Transactional
    public void deleteFamily(Integer id) {
        Families f = families.findById(id).orElseThrow(() -> bad("Сім'ю не знайдено"));
        users.deleteAll(users.findByFamilyCode(f.getCode()));
        families.delete(f);
    }
}
