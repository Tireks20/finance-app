package org.finance;

import com.fasterxml.jackson.annotation.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import lombok.Getter;
import lombok.Setter;

/** Сутності БД: users, families, family_members, income, expenses. */
public class Model {

    @Entity @Table(name = "users") @Getter @Setter
    public static class UserData {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @Column(unique = true, nullable = false) private String username;
        @JsonIgnore @Column(nullable = false) private String password;
        private String role = "ROLE_USER";
        @Column(name = "family_code") private String familyCode;
    }

    @Entity @Table(name = "families") @Getter @Setter
    public static class Families {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "family_id") private Integer id;
        @Column(unique = true, nullable = false) private String code;
        @Column(name = "created_at") private LocalDateTime createdAt = LocalDateTime.now();
        @JsonIgnore @OneToMany(mappedBy = "family", cascade = CascadeType.ALL, orphanRemoval = true)
        private List<FamilyMembers> members = new ArrayList<>();
    }

    @Entity @Table(name = "family_members") @Getter @Setter
    public static class FamilyMembers {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "user_id") private Integer id;
        @JsonIgnore @ManyToOne(optional = false) @JoinColumn(name = "family_id") private Families family;
        private String name;
        private String role;
        @Column(precision = 38, scale = 2) private BigDecimal amount = BigDecimal.ZERO;
        private String color;
        private String icon;
        /** Логін акаунта цього члена сім'ї (якщо для нього створено акаунт). */
        private String username;
        @Column(name = "created_at") private LocalDateTime createdAt = LocalDateTime.now();
        @JsonIgnore @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true) private List<Income> income = new ArrayList<>();
        @JsonIgnore @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true) private List<Expenses> expenses = new ArrayList<>();
    }

    @MappedSuperclass @Getter @Setter
    public static abstract class Tx {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Integer id;
        @JsonIgnore @ManyToOne(optional = false) @JoinColumn(name = "family_member_id") private FamilyMembers member;
        @Column(nullable = false) private double amount;
        private String description;
        private String category;
        private LocalDateTime date = LocalDateTime.now();
        @Column(name = "created_at") private LocalDateTime createdAt = LocalDateTime.now();
        @JsonProperty("memberId") public Integer memberId() { return member.getId(); }
        @JsonProperty("memberName") public String memberName() { return member.getName(); }
    }

    @Entity @Table(name = "income")
    @AttributeOverrides({@AttributeOverride(name = "id", column = @Column(name = "income_id")),
                         @AttributeOverride(name = "date", column = @Column(name = "income_date"))})
    public static class Income extends Tx {}

    @Entity @Table(name = "expenses")
    @AttributeOverrides({@AttributeOverride(name = "id", column = @Column(name = "expense_id")),
                         @AttributeOverride(name = "date", column = @Column(name = "expense_date"))})
    public static class Expenses extends Tx {}
}
