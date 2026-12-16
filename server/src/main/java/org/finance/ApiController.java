package org.finance;

import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.finance.Model.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

/** REST API застосунку. */
@RestController
@RequestMapping("/api")
public class ApiController {
    public record AuthDto(String username, String password, String familyCode) {}
    public record ProfileDto(String username, String password) {}
    public record MemberDto(String name, String role, String color, String icon, String username, String password) {}
    public record TxDto(Integer memberId, double amount, String category, String description, LocalDateTime date) {}

    private final FinanceService svc;
    public ApiController(FinanceService svc) { this.svc = svc; }

    // --- автентифікація і профіль ---
    @PostMapping("/auth/register")
    public Map<String, Object> register(@RequestBody AuthDto d) { return svc.register(d.username(), d.password(), d.familyCode()); }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody AuthDto d) { return svc.login(d.username(), d.password()); }

    @GetMapping("/profile")
    public Map<String, Object> profile(Principal p) { return svc.profile(p.getName()); }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(Principal p, @RequestBody ProfileDto d) {
        return svc.updateProfile(p.getName(), d.username(), d.password());
    }

    // --- сім'я ---
    @GetMapping("/members")
    public List<FamilyMembers> members(Principal p) { return svc.members(p.getName()); }

    @PostMapping("/members")
    public FamilyMembers addMember(Principal p, @RequestBody MemberDto d) {
        return svc.addMember(p.getName(), d.name(), d.role(), d.color(), d.icon(), d.username(), d.password());
    }

    @PutMapping("/members/{id}")
    public FamilyMembers updateMember(Principal p, @PathVariable Integer id, @RequestBody MemberDto d) {
        return svc.updateMember(p.getName(), id, d.name(), d.role(), d.color(), d.icon(), d.username(), d.password());
    }

    @DeleteMapping("/members/{id}")
    public void deleteMember(Principal p, @PathVariable Integer id) { svc.deleteMember(p.getName(), id); }

    // --- доходи та витрати (фільтри: період, член сім'ї, категорія) ---
    @GetMapping("/{kind:income|expenses}")
    public List<? extends Tx> list(@PathVariable String kind, Principal p,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer memberId, @RequestParam(required = false) String category) {
        return svc.list(kind, p.getName(), from, to, memberId, category);
    }

    @PostMapping("/{kind:income|expenses}")
    public Tx add(@PathVariable String kind, Principal p, @RequestBody TxDto d) {
        return svc.add(kind, p.getName(), d.memberId(), d.amount(), d.category(), d.description(), d.date());
    }

    @DeleteMapping("/{kind:income|expenses}/{id}")
    public void delete(@PathVariable String kind, @PathVariable Integer id, Principal p) { svc.delete(kind, p.getName(), id); }

    @GetMapping("/balance")
    public Map<String, Object> balance(Principal p) { return svc.balance(p.getName()); }

    @GetMapping("/stats")
    public Map<String, Object> stats(Principal p,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return svc.stats(p.getName(), from, to);
    }

    // --- адміністратор ---
    @GetMapping("/admin/families")
    public List<Map<String, Object>> families() { return svc.allFamilies(); }

    @GetMapping("/admin/families/{id}/transactions")
    public List<Map<String, Object>> familyTransactions(@PathVariable Integer id) { return svc.familyTransactions(id); }

    @GetMapping("/admin/transactions")
    public List<Map<String, Object>> allTransactions() { return svc.allTransactions(); }

    @PutMapping("/admin/tx/{kind:income|expenses}/{id}")
    public Map<String, Object> adminUpdateTx(@PathVariable String kind, @PathVariable Integer id, @RequestBody TxDto d) {
        return svc.adminUpdateTx(kind, id, d.amount(), d.category(), d.description(), d.date());
    }

    @DeleteMapping("/admin/families/{id}")
    public void deleteFamily(@PathVariable Integer id) { svc.deleteFamily(id); }

    @DeleteMapping("/admin/tx/{kind:income|expenses}/{id}")
    public void adminDeleteTx(@PathVariable String kind, @PathVariable Integer id) { svc.adminDeleteTx(kind, id); }
}
