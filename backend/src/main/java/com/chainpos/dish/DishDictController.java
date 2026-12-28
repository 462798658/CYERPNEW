package com.chainpos.dish;

import com.chainpos.common.Ctx;
import com.chainpos.common.Result;
import com.chainpos.common.SqlUtil;
import com.chainpos.security.RequirePerm;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class DishDictController {
    private final JdbcTemplate jdbc;

    public DishDictController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/dish-practices")
    @RequirePerm("basic:dish:list")
    public Result<Map<String, Object>> practices(@RequestParam(required = false) String category,
                                                 @RequestParam(required = false) String keyword) {
        StringBuilder sql = new StringBuilder("""
                SELECT p.id, p.group_id, p.practice_category, p.practice_name, p.add_type, p.add_amount, p.pos_code,
                       g.group_name
                FROM prod_practice p
                LEFT JOIN prod_practice_group g ON g.id = p.group_id AND g.tenant_id = p.tenant_id
                WHERE p.tenant_id = ? AND p.deleted_flag = 0 AND p.status = 1
                  AND (p.group_id = 0 OR (g.deleted_flag = 0 AND g.status = 1))
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (Ctx.user() != null && Ctx.user().isStoreScoped()) {
            sql.append(" AND p.store_id IN (0, ?)");
            args.add(Ctx.currentStoreId());
        }
        String cat = category == null ? "" : category.trim();
        if (!cat.isEmpty() && !"全部".equals(cat)) {
            sql.append(" AND g.group_name = ?");
            args.add(cat);
        }
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            sql.append(" AND (p.practice_name LIKE ? OR p.pos_code LIKE ?)");
            args.add("%" + kw + "%");
            args.add("%" + kw + "%");
        }
        sql.append(" ORDER BY g.sort, p.group_sort, p.id");
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("category", SqlUtil.str(r.get("group_name")).isEmpty()
                    ? r.get("practice_category") : r.get("group_name"));
            m.put("groupId", SqlUtil.longOf(r.get("group_id")));
            m.put("practiceName", r.get("practice_name"));
            m.put("addType", SqlUtil.intOf(r.get("add_type"), 0));
            m.put("addAmount", r.get("add_amount"));
            m.put("posCode", SqlUtil.str(r.get("pos_code")));
            records.add(m);
        }
        Set<String> categories = new LinkedHashSet<>();
        StringBuilder catSql = new StringBuilder("""
                SELECT g.group_name FROM prod_practice_group g
                WHERE g.tenant_id = ? AND g.deleted_flag = 0 AND g.status = 1
                """);
        List<Object> catArgs = new ArrayList<>();
        catArgs.add(Ctx.tenantId());
        if (Ctx.user() != null && Ctx.user().isStoreScoped()) {
            catSql.append(" AND g.store_id IN (0, ?)");
            catArgs.add(Ctx.currentStoreId());
        }
        catSql.append(" ORDER BY g.sort, g.id");
        for (Map<String, Object> r : jdbc.queryForList(catSql.toString(), catArgs.toArray())) {
            String name = SqlUtil.str(r.get("group_name"));
            if (!name.isEmpty()) categories.add(name);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("categories", new ArrayList<>(categories));
        out.put("records", records);
        return Result.ok(out);
    }

    @GetMapping("/dish-spec-dict")
    @RequirePerm("basic:dish:list")
    public Result<List<Map<String, Object>>> specDict() {
        StringBuilder sql = new StringBuilder("""
                SELECT id, spec_name, status FROM prod_spec_dict
                WHERE tenant_id = ? AND deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (Ctx.user() != null && Ctx.user().isStoreScoped()) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(Ctx.currentStoreId());
        }
        sql.append(" ORDER BY sort, id");
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("specName", r.get("spec_name"));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            out.add(m);
        }
        return Result.ok(out);
    }
}
