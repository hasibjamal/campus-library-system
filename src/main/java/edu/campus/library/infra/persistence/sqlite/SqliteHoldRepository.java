package edu.campus.library.infra.persistence.sqlite;

import edu.campus.library.domain.hold.Hold;
import edu.campus.library.domain.hold.HoldStatus;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class SqliteHoldRepository extends JdbcRepository<Hold> {

    public SqliteHoldRepository(SqliteDatabase db) {
        super(db);
    }

    @Override
    protected String table() {
        return "holds";
    }

    @Override
    protected List<String> columns() {
        return List.of("id", "book_id", "member_id", "joined_on", "status", "ready_on");
    }

    @Override
    protected void bind(PreparedStatement st, Hold h) throws SQLException {
        st.setString(1, h.id());
        st.setString(2, h.bookId());
        st.setString(3, h.memberId());
        st.setString(4, text(h.joinedOn()));
        st.setString(5, h.status().name());
        st.setString(6, text(h.readyOn()));
    }

    @Override
    protected Hold map(ResultSet rs) throws SQLException {
        return Hold.restore(rs.getString("id"), rs.getString("book_id"), rs.getString("member_id"),
                date(rs, "joined_on"), HoldStatus.valueOf(rs.getString("status")), date(rs, "ready_on"));
    }
}
