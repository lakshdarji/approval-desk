package io.github.lakshdarji.approvals.demo;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Random;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Two made-up companies with made-up people. Runs only with the "demo" profile, and only on an empty database. */
@Component
@Profile("demo")
class DemoData implements ApplicationRunner {
    private static final String[] LEAVE = {"Family visit", "Summer holiday", "Long weekend", "Moving house", "Medical appointment"};
    private static final String[] EXPENSES = {"Train to client site", "Team lunch", "Desk monitor", "Conference ticket", "Parking", "Software licence"};

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final String password;
    private final int perCompany;

    DemoData(JdbcTemplate jdbc, PasswordEncoder passwords, @Value("${app.demo.password}") String password,
             @Value("${app.demo.requests-per-company}") int perCompany) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.password = password;
        this.perCompany = perCompany;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (jdbc.queryForObject("select count(*) from company", Integer.class) > 0) return;
        String hash = passwords.encode(password);
        company("Birch Studio", "birch.example", hash, "Maya Chen", "Owen Clarke", "Priya Nair", "Tom Alvarez", "Zoe Martin");
        company("Harbour Logistics", "harbour.example", hash, "Daniel Okafor", "Ines Costa", "Liam Walsh", "Sara Haddad", "Ben Kowalski");
    }

    /** The first two people are managers. */
    private void company(String name, String domain, String hash, String... people) {
        UUID company = UUID.randomUUID();
        jdbc.update("insert into company (id, name) values (?, ?)", company, name);
        var ids = new ArrayList<UUID>();
        for (String person : people) {
            UUID id = UUID.randomUUID();
            jdbc.update("insert into app_user (id, company_id, email, full_name, password_hash, role) values (?, ?, ?, ?, ?, ?)",
                    id, company, person.split(" ")[0].toLowerCase() + "@" + domain, person, hash, ids.size() < 2 ? "MANAGER" : "EMPLOYEE");
            ids.add(id);
        }
        var random = new Random(name.hashCode()); // the same demo every time
        var rows = new ArrayList<Object[]>();
        for (int i = 0; i < perCompany; i++) {
            boolean recent = i < 6; // a short queue waiting for a manager
            boolean leave = random.nextInt(3) == 0;
            UUID requester = ids.get(1 + random.nextInt(ids.size() - 1));
            int draw = random.nextInt(10);
            String status = recent ? "PENDING" : draw < 7 ? "APPROVED" : draw < 9 ? "REJECTED" : "CANCELLED";
            boolean decided = status.equals("APPROVED") || status.equals("REJECTED");
            Instant created = Instant.now().minus(recent ? 2 + i * 9 : 96 + random.nextInt(4000), ChronoUnit.HOURS);
            LocalDate start = LocalDate.now().plusDays(recent ? 10 + i * 4 : -random.nextInt(150));
            rows.add(new Object[]{UUID.randomUUID(), company, requester, leave ? "LEAVE" : "EXPENSE",
                    leave ? LEAVE[random.nextInt(LEAVE.length)] : EXPENSES[random.nextInt(EXPENSES.length)],
                    leave ? Date.valueOf(start) : null, leave ? Date.valueOf(start.plusDays(random.nextInt(8))) : null,
                    leave ? null : BigDecimal.valueOf(1200 + random.nextInt(60000), 2), status, decided ? ids.get(0) : null,
                    status.equals("REJECTED") ? "Please resubmit with more detail." : null, Timestamp.from(created),
                    decided ? Timestamp.from(created.plus(1 + random.nextInt(60), ChronoUnit.HOURS)) : null});
            if (rows.size() == 5000 || i == perCompany - 1) {
                jdbc.batchUpdate("""
                        insert into approval_request (id, company_id, requester_id, type, title, start_date, end_date, amount,
                            status, decided_by_id, decision_note, created_at, decided_at)
                        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", rows);
                rows.clear();
            }
        }
    }
}
