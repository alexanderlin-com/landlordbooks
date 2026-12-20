package com.alexanderlin.landlordbooks.ledger;

import java.sql.ResultSet;
import java.sql.SQLException;

/** Small JDBC helpers. */
public final class Jdbc {

    private Jdbc() {
    }

    public static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }
}
