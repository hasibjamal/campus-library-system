package edu.campus.library.infra.persistence.sqlite;

import edu.campus.library.domain.account.Account;
import edu.campus.library.domain.account.Role;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class SqliteAccountRepository extends JdbcRepository<Account> {

    public SqliteAccountRepository(SqliteDatabase db) {
        super(db);
    }

    @Override
    protected String table() {
        return "accounts";
    }

    @Override
    protected List<String> columns() {
        return List.of("id", "password_hash", "role", "member_id", "created_on");
    }

    @Override
    protected void bind(PreparedStatement st, Account a) throws SQLException {
        st.setString(1, a.id());
        st.setString(2, a.passwordHash());
        st.setString(3, a.role().name());
        st.setString(4, a.memberId());
        st.setString(5, text(a.createdOn()));
    }

    @Override
    protected Account map(ResultSet rs) throws SQLException {
        return new Account(rs.getString("id"), rs.getString("password_hash"), Role.valueOf(rs.getString("role")),
                rs.getString("member_id"), date(rs, "created_on"));
    }
}
