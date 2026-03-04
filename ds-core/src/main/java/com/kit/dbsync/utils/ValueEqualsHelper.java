package com.kit.dbsync.utils;

import org.jetbrains.annotations.NotNull;

import java.time.*;
import java.time.temporal.Temporal;
import java.util.Date;

/**
 * 判断两个值是否可被视为相等
 *
 * @author kitkack
 * @since 2026/3/4
 */
public class ValueEqualsHelper {
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    /**
     * 比较两个值是否可被视为相等
     */
    public static boolean equals(Object a, Object b) {
        // 先进行空值判断
        if(a == null){
            return b == null;
        }
        if(b == null){
            return false;
        }
        // 如果两个值类型，则直接进行判断
        if(a.getClass() == b.getClass()){
            return a.equals(b);
        }
        if(a instanceof Number){
            if(b instanceof Boolean){
                // 布尔值判断
                return (((Number)a).intValue() > 0) ==  (boolean) b;
            }
        }else if(a instanceof Boolean){
            if(b instanceof Number bn){
                // 布尔值判断
                return (boolean) a == ((bn).intValue() > 0);
            }else if(b instanceof String bs){
                boolean x = "true".equalsIgnoreCase(bs) || "1".equals(bs) || "on".equalsIgnoreCase(bs) || "yes".equalsIgnoreCase(bs) || "y".equalsIgnoreCase(bs);
                return ((boolean) a) == x;
            }
        }else if(a instanceof Date){
            if(b instanceof Date bd){
                // 日期类型可能为 Date Timestamp Time 等,不同的子类字符串格式化格式存在差异（无法比较），这里需要先转换比较
                return ((Date)a).getTime() == bd.getTime();
            }else if(b instanceof Temporal bt){
                return isDateEquals((Date)a, bt);
            }
        }else if(a instanceof String as){
            if(b instanceof Boolean bb){
                boolean x = "true".equalsIgnoreCase(as) || "1".equals(as) || "on".equalsIgnoreCase(as) || "yes".equalsIgnoreCase(as) || "y".equalsIgnoreCase(as);
                return bb == x;
            }
        }else if(a instanceof Temporal){
            if(b instanceof Date bd){
                return isDateEquals(bd, (Temporal)a);
            }
        }

        // 其他类型，统一进行字符串比较
        return a.toString().equals(b.toString());
    }


    /**
     * 判断两个日期是否相等
     */
    private static boolean isDateEquals(@NotNull Date date,@NotNull  Temporal temporal){
        // date -> instant
        Instant instantFromDate = date.toInstant();
        if(temporal instanceof ZonedDateTime z){
            return z.withZoneSameInstant(SHANGHAI).toInstant().equals(instantFromDate);
        }else if(temporal instanceof LocalDateTime l){
            return l.atZone(SHANGHAI).toInstant().equals(instantFromDate);
        }else if(temporal instanceof LocalDate l){
            return l.atStartOfDay(SHANGHAI).toInstant().equals(instantFromDate);
        }else if(temporal instanceof Instant i){
            return i.equals(instantFromDate);
        }else if(temporal instanceof OffsetDateTime o){
            return o.withOffsetSameInstant(SHANGHAI.getRules().getOffset(instantFromDate)).toInstant().equals(instantFromDate);
        }else {
            try{
                return Instant.from(temporal).equals(instantFromDate);
            }catch (DateTimeException e){
                return false;
            }
        }

    }
}
