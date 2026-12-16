package org.finance;

import java.util.*;
import org.finance.Model.*;
import org.springframework.data.jpa.repository.JpaRepository;

public class Repos {
    public interface Users extends JpaRepository<UserData, Long> {
        Optional<UserData> findByUsername(String username);
        List<UserData> findByFamilyCode(String code);
    }
    public interface Families_ extends JpaRepository<Families, Integer> { Optional<Families> findByCode(String code); }
    public interface Members extends JpaRepository<FamilyMembers, Integer> { List<FamilyMembers> findByFamily_Id(Integer familyId); }
    public interface IncomeRepo extends JpaRepository<Income, Integer> { List<Income> findByMember_Family_IdOrderByDateDesc(Integer familyId); }
    public interface ExpensesRepo extends JpaRepository<Expenses, Integer> { List<Expenses> findByMember_Family_IdOrderByDateDesc(Integer familyId); }
}
