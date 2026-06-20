package com.dam.dao;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 测试说明：Mapper/DAO 测试，验证 SQL、实体字段和测试数据是否匹配。
 */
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
