package com.dam.dao;

import java.text.SimpleDateFormat;
import java.util.Date;

public final class H2MysqlFunctions {

    private H2MysqlFunctions() {
    }

    public static String dateFormat(Date date, String mysqlPattern) {
        if (date == null || mysqlPattern == null) {
            return null;
        }
        String javaPattern = mysqlPattern
                .replace("%Y", "yyyy")
                .replace("%m", "MM")
                .replace("%d", "dd")
                .replace("%H", "HH")
                .replace("%i", "mm")
                .replace("%s", "ss");
        return new SimpleDateFormat(javaPattern).format(date);
    }
}
