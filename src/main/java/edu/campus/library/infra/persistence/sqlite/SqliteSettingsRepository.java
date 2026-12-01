package edu.campus.library.infra.persistence.sqlite;

import edu.campus.library.domain.settings.LibrarySettings;
import edu.campus.library.domain.settings.TypeRules;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** One row with the library's lending rules. */
public class SqliteSettingsRepository extends JdbcRepository<LibrarySettings> {

    public SqliteSettingsRepository(SqliteDatabase db) {
        super(db);
    }

    @Override
    protected String table() {
        return "settings";
    }

    @Override
    protected List<String> columns() {
        return List.of("id",
                "student_loan_days", "student_max_loans", "student_fine_per_day", "student_grace_days", "student_fine_cap",
                "staff_loan_days", "staff_max_loans", "staff_fine_per_day", "staff_grace_days", "staff_fine_cap",
                "fine_limit");
    }

    @Override
    protected void bind(PreparedStatement st, LibrarySettings s) throws SQLException {
        st.setString(1, s.id());
        bindRules(st, 2, s.student());
        bindRules(st, 7, s.staff());
        st.setString(12, s.fineLimit().toPlainString());
    }

    private static void bindRules(PreparedStatement st, int at, TypeRules r) throws SQLException {
        st.setInt(at, r.loanDays());
        st.setInt(at + 1, r.maxLoans());
        st.setString(at + 2, r.finePerDay().toPlainString());
        st.setInt(at + 3, r.graceDays());
        st.setString(at + 4, r.fineCap().toPlainString());
    }

    @Override
    protected LibrarySettings map(ResultSet rs) throws SQLException {
        return new LibrarySettings(rules(rs, "student_"), rules(rs, "staff_"), money(rs, "fine_limit"));
    }

    private static TypeRules rules(ResultSet rs, String prefix) throws SQLException {
        return new TypeRules(rs.getInt(prefix + "loan_days"), rs.getInt(prefix + "max_loans"),
                money(rs, prefix + "fine_per_day"), rs.getInt(prefix + "grace_days"), money(rs, prefix + "fine_cap"));
    }
}
