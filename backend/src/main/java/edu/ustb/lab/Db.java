package edu.ustb.lab;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class Db {
    public final JdbcTemplate jdbc;
    public Db(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public List<Map<String,Object>> rows(String sql, Object... args) {
        return jdbc.query(sql, (rs,n) -> {
            Map<String,Object> row = new LinkedHashMap<>();
            var meta = rs.getMetaData();
            for(int i=1;i<=meta.getColumnCount();i++) {
                String label=meta.getColumnLabel(i).toLowerCase(Locale.ROOT);
                StringBuilder key=new StringBuilder(); boolean upper=false;
                for(char c:label.toCharArray()) { if(c=='_') upper=true; else {key.append(upper?Character.toUpperCase(c):c);upper=false;} }
                Object value=rs.getObject(i);
                if(value instanceof Timestamp ts) value=ts.toLocalDateTime().toString();
                row.put(key.toString(),value);
            }
            return row;
        },args);
    }
    public Map<String,Object> one(String sql,Object... args) {
        var list=rows(sql,args); if(list.isEmpty()) throw new ApiError(404,"记录不存在"); return list.get(0);
    }
    public long count(String sql,Object... args) { return Objects.requireNonNull(jdbc.queryForObject(sql,Long.class,args)); }
    public long insert(String sql,Object... args) {
        return Objects.requireNonNull(jdbc.queryForObject(sql+" RETURNING id",Long.class,args));
    }
    public void audit(long actor,String action,Long entity,String summary) {
        jdbc.update("INSERT INTO audit_log(actor_id,action,entity_id,summary) VALUES(?,?,?,?)",actor,action,entity,summary);
    }
}
