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
                SELECT id, practice_category, practice_name, add_type, add_amount
                FROM prod_practice WHERE tenant_id = ? AND deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        String cat = category == null ? "" : category.trim();
        if (!cat.isEmpty() && !"全部".equals(cat)) {
            sql.append(" AND practice_category = ?");
            args.add(cat);
        }
        String kw = keyword == null ? "" : keyword.trim();
        if (!kw.isEmpty()) {
            sql.append(" AND practice_name LIKE ?");
            args.add("%" + kw + "%");
        }
        sql.append(" ORDER BY sort, id");
        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("category", r.get("practice_category"));
            m.put("practiceName", r.get("practice_name"));
            m.put("addType", SqlUtil.intOf(r.get("add_type"), 0));
            m.put("addAmount", r.get("add_amount"));
            records.add(m);
        }
        Set<String> categories = new LinkedHashSet<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT DISTINCT practice_category FROM prod_practice
                WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY practice_category
                """, Ctx.tenantId())) {
            String name = SqlUtil.str(r.get("practice_category"));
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
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, spec_name, status FROM prod_spec_dict
                WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY sort, id
                """, Ctx.tenantId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", SqlUtil.longOf(r.get("id")));
            m.put("specName", r.get("spec_name"));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            out.add(m);
        }
        return Result.ok(out);
    }
}
