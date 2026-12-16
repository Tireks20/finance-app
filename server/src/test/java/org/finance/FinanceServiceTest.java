package org.finance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.finance.Model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

/** Модульні тести бізнес-логіки (JUnit 5 + Mockito). */
@ExtendWith(MockitoExtension.class)
class FinanceServiceTest {
    @Mock Repos.Users users;
    @Mock Repos.Families_ families;
    @Mock Repos.Members members;
    @Mock Repos.IncomeRepo income;
    @Mock Repos.ExpensesRepo expenses;
    @Mock PasswordEncoder enc;
    @Mock Security.JwtService jwt;
    FinanceService svc;

    @BeforeEach
    void setUp() { svc = new FinanceService(users, families, members, income, expenses, enc, jwt); }

    private static Income inc(double amount) { Income i = new Income(); i.setAmount(amount); return i; }
    private static Expenses exp(double amount, String category) {
        Expenses e = new Expenses(); e.setAmount(amount); e.setCategory(category); return e;
    }

    private void givenFamily() {
        UserData u = new UserData(); u.setUsername("a"); u.setFamilyCode("F");
        Families f = new Families(); f.setId(1); f.setCode("F");
        when(users.findByUsername("a")).thenReturn(Optional.of(u));
        when(families.findByCode("F")).thenReturn(Optional.of(f));
    }

    @Test
    void addRejectsNonPositiveAmount() {
        assertThatThrownBy(() -> svc.add("income", "a", 1, 0, "Зарплата", "x", null))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void registerRejectsShortPassword() {
        assertThatThrownBy(() -> svc.register("user", "123", null)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void registerRejectsDuplicateUser() {
        when(users.findByUsername("a")).thenReturn(Optional.of(new UserData()));
        assertThatThrownBy(() -> svc.register("a", "secret1", null)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void registerCreatesNewFamilyWhenCodeIsBlank() {
        when(users.findByUsername("new")).thenReturn(Optional.empty());
        when(enc.encode("secret1")).thenReturn("hash");
        when(families.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Map<String, Object> r = svc.register("new", "secret1", "");
        assertThat(r.get("username")).isEqualTo("new");
        assertThat((String) r.get("familyCode")).hasSize(6);
    }

    @Test
    void loginRejectsWrongPassword() {
        UserData u = new UserData(); u.setPassword("hash");
        when(users.findByUsername("a")).thenReturn(Optional.of(u));
        when(enc.matches("bad", "hash")).thenReturn(false);
        assertThatThrownBy(() -> svc.login("a", "bad")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void balanceIsIncomeMinusExpenses() {
        givenFamily();
        when(income.findByMember_Family_IdOrderByDateDesc(1)).thenReturn(List.of(inc(100), inc(50)));
        when(expenses.findByMember_Family_IdOrderByDateDesc(1)).thenReturn(List.of(exp(30, "Їжа")));
        assertThat(((Number) svc.balance("a").get("balance")).doubleValue()).isEqualTo(120.0);
    }

    @Test
    void listFiltersByCategory() {
        givenFamily();
        when(expenses.findByMember_Family_IdOrderByDateDesc(1)).thenReturn(List.of(exp(30, "Їжа"), exp(20, "Транспорт")));
        assertThat(svc.list("expenses", "a", null, null, null, "Їжа")).hasSize(1);
    }
}
