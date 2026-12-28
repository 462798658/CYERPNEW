package com.chainpos.badge;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜品角标：角标字典（名称、展示风格、图片、来源、状态）+ 角标与菜品多对多关联。
 * 门店归属：store_id=0 为总部下发（门店只读、全店通用），store_id>0 为门店自建、仅本店可见。
 * 系统角标（source_type=1）不可删除，仅可停用。
 */
@Service
public class BadgeService {
    private static final int MAX_NAME_LENGTH = 4;
    private static final long MAX_IMAGE_SIZE = 2L * 1024 * 1024;
    private static final Set<String> IMAGE_EXTS = Set.of("jpg", "jpeg", "png");

    private final JdbcTemplate jdbc;
    private final IdGen idGen;
    private final Path uploadRoot;

    public BadgeService(JdbcTemplate jdbc, IdGen idGen,
                        @Value("${app.upload-dir:./data/uploads}") String uploadDir) {
        this.jdbc = jdbc;
        this.idGen = idGen;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    // ==================== 列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        int status = SqlUtil.intOf(q.get("status"), 1);
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE b.tenant_id = ? AND b.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND b.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND b.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (status >= 0) {
            where.append(" AND b.status = ?");
            args.add(status);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND b.badge_name LIKE ?");
            args.add("%" + keyword + "%");
        }

        String from = """
                FROM dish_badge b
                LEFT JOIN sys_store st ON st.id = b.store_id
                """ + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, args.toArray());

        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT b.*, st.store_name, (SELECT COUNT(*) FROM dish_badge_relation r "
                        + "JOIN prod_dish d ON d.id = r.dish_id AND d.tenant_id = r.tenant_id AND d.deleted_flag = 0 "
                        + "WHERE r.badge_id = b.id) AS dish_count "
                        + from + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            records.add(rowView(r));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        out.put("scopeStoreId", scopeStore);
        return out;
    }

    private String orderBy(String field, String order) {
        String column = switch (field) {
            case "badgeName" -> "b.badge_name";
            case "displayType" -> "b.display_type";
            case "sourceType" -> "b.source_type";
            case "dishCount" -> "dish_count";
            case "status" -> "b.status";
            default -> "";
        };
        if (!column.isEmpty() && ("asc".equals(order) || "desc".equals(order))) {
            String direction = "desc".equals(order) ? "DESC" : "ASC";
            return column + " " + direction + ", b.id";
        }
        return "b.id";
    }

    private Map<String, Object> rowView(Map<String, Object> r) {
        long id = SqlUtil.longOf(r.get("id"));
        long storeId = SqlUtil.longOf(r.get("store_id"));
        int displayType = SqlUtil.intOf(r.get("display_type"), 1);
        int sourceType = SqlUtil.intOf(r.get("source_type"), 2);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", storeId);
        m.put("storeName", storeId <= 0 ? "全部门店" : SqlUtil.str(r.get("store_name")));
        m.put("badgeName", r.get("badge_name"));
        m.put("displayType", displayType);
        m.put("displayTypeName", displayType == 1 ? "图片" : "文本");
        m.put("imageUrl", SqlUtil.str(r.get("image_url")));
        m.put("sourceType", sourceType);
        m.put("sourceTypeName", sourceType == 1 ? "系统" : "自定义");
        m.put("isSystem", sourceType == 1);
        m.put("status", SqlUtil.intOf(r.get("status"), 1));
        m.put("dishCount", SqlUtil.intOf(r.get("dish_count"), 0));
        m.put("readOnly", readOnly(storeId));
        m.put("updatedAt", r.get("updated_at"));
        return m;
    }

    /** 业务下拉：仅启用，供菜品资料 / 点单端选择 */
    public List<Map<String, Object>> options(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        StringBuilder sql = new StringBuilder("""
                SELECT id, badge_name, display_type, image_url, source_type FROM dish_badge
                WHERE tenant_id = ? AND deleted_flag = 0 AND status = 1
                """);
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            sql.append(" AND store_id IN (0, ?)");
            args.add(storeFilter);
        }
        sql.append(" ORDER BY id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            String name = SqlUtil.str(r.get("badge_name"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("label", name);
            m.put("value", name);
            m.put("displayType", SqlUtil.intOf(r.get("display_type"), 1));
            m.put("imageUrl", SqlUtil.str(r.get("image_url")));
            out.add(m);
        }
        return out;
    }

    // ==================== 新增 / 修改 ====================

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        long storeId = targetStore(body);
        String name = checkName(body.get("badgeName"));
        assertNameUnique(name, storeId, null);
        int displayType = checkDisplayType(body.get("displayType"));
        String imageUrl = checkImage(displayType, body.get("imageUrl"));
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO dish_badge (id, tenant_id, store_id, badge_name, display_type, image_url,
                    source_type, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, name, displayType, imageUrl, 2, 1,
                Ctx.userId(), Ctx.userId());
        return detail(id);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkName(body.get("badgeName"));
        assertNameUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        int displayType = checkDisplayType(body.get("displayType"));
        String imageUrl = checkImage(displayType, body.get("imageUrl"));
        jdbc.update("""
                UPDATE dish_badge SET badge_name = ?, display_type = ?, image_url = ?, updated_by = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, displayType, imageUrl, Ctx.userId(), id, Ctx.tenantId());
        return detail(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE dish_badge SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", status, Ctx.userId(), id, Ctx.tenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        return out;
    }

    @Transactional
    public void delete(long id, boolean force) {
        Map<String, Object> row = load(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (SqlUtil.intOf(row.get("source_type"), 2) == 1) {
            throw new BizException("系统内置角标不可删除，请改为停用");
        }
        int refs = dishCount(id);
        if (refs > 0 && !force) {
            throw new BizException("该角标已关联 " + refs + " 个菜品，删除后菜品将不再展示此角标");
        }
        if (refs > 0) {
            jdbc.update("DELETE FROM dish_badge_relation WHERE tenant_id = ? AND badge_id = ?",
                    Ctx.tenantId(), id);
        }
        jdbc.update("UPDATE dish_badge SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    /** 批量删除：系统角标或已关联角标整体拦截，不做部分删除 */
    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        List<String> blocked = new ArrayList<>();
        List<Long> deletable = new ArrayList<>();
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            Map<String, Object> row = load(id);
            assertWritable(SqlUtil.longOf(row.get("store_id")));
            String name = SqlUtil.str(row.get("badge_name"));
            if (SqlUtil.intOf(row.get("source_type"), 2) == 1) {
                blocked.add(name + "（系统内置，不可删除）");
                continue;
            }
            int refs = dishCount(id);
            if (refs > 0) {
                blocked.add(name + "（已关联 " + refs + " 个菜品）");
                continue;
            }
            deletable.add(id);
        }
        if (!blocked.isEmpty()) {
            throw new BizException("以下角标无法删除，请先解除关联或改为停用：" + String.join("、", blocked));
        }
        for (Long id : deletable) {
            jdbc.update("UPDATE dish_badge SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", deletable.size());
        out.put("failCount", 0);
        out.put("failures", new ArrayList<>());
        return out;
    }

    // ==================== 关联菜品 ====================

    /** 已关联菜品（含已下架，前端置灰提示） */
    public Map<String, Object> linkedDishes(long badgeId, Map<String, Object> q) {
        load(badgeId);
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;
        String keyword = SqlUtil.str(q.get("keyword"));
        StringBuilder where = new StringBuilder(" WHERE r.tenant_id = ? AND r.badge_id = ? AND d.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.add(badgeId);
        if (!keyword.isEmpty()) {
            where.append(" AND (d.dish_name LIKE ? OR d.dish_code LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        String from = " FROM dish_badge_relation r JOIN prod_dish d ON d.id = r.dish_id AND d.tenant_id = r.tenant_id "
                + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT d.* " + from + " ORDER BY d.id LIMIT ? OFFSET ?",
                pageArgs.toArray());
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) records.add(dishView(r));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    /** 可选菜品（仅在售、未删除），供选择菜品弹窗 */
    public Map<String, Object> dishOptions(Map<String, Object> q) {
        long categoryId = SqlUtil.longOf(q.get("categoryId"));
        String keyword = SqlUtil.str(q.get("keyword"));
        String barcode = SqlUtil.str(q.get("barcode"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE d.tenant_id = ? AND d.deleted_flag = 0 AND d.status = 1");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (categoryId > 0) {
            Set<Long> ids = categoryWithChildren(categoryId);
            where.append(" AND d.category_id IN (").append(placeholders(ids.size())).append(")");
            args.addAll(ids);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (d.dish_name LIKE ? OR d.dish_code LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }
        if (!barcode.isEmpty()) {
            where.append(" AND d.dish_code LIKE ?");
            args.add("%" + barcode + "%");
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM prod_dish d" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT d.* FROM prod_dish d" + where
                + " ORDER BY d.sort, d.id LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<Long, String> specSummary = specSummaries(rows);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> view = dishView(r);
            view.put("specSummary", specSummary.getOrDefault(SqlUtil.longOf(r.get("id")), ""));
            records.add(view);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    /** 全量覆盖角标的关联菜品集合 */
    @Transactional
    public Map<String, Object> saveDishes(long badgeId, List<Object> dishIds) {
        Map<String, Object> row = load(badgeId);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        Set<Long> ids = new LinkedHashSet<>();
        for (Object raw : dishIds) {
            long id = SqlUtil.longOf(raw);
            if (id > 0) ids.add(id);
        }
        if (!ids.isEmpty()) {
            List<Object> args = new ArrayList<>();
            args.add(Ctx.tenantId());
            args.addAll(ids);
            Long exists = jdbc.queryForObject("SELECT COUNT(*) FROM prod_dish WHERE tenant_id = ? AND deleted_flag = 0 "
                    + "AND id IN (" + placeholders(ids.size()) + ")", Long.class, args.toArray());
            if (exists == null || exists != ids.size()) throw new BizException("存在无效的菜品，请刷新后重试");
        }
        jdbc.update("DELETE FROM dish_badge_relation WHERE tenant_id = ? AND badge_id = ?",
                Ctx.tenantId(), badgeId);
        for (Long dishId : ids) {
            jdbc.update("""
                    INSERT INTO dish_badge_relation (id, tenant_id, badge_id, dish_id) VALUES (?,?,?,?)
                    """, idGen.next(), Ctx.tenantId(), badgeId, dishId);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(badgeId));
        out.put("dishCount", ids.size());
        return out;
    }

    // ==================== 图片上传 ====================

    public Map<String, Object> uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择图片");
        String ext = extOf(file.getOriginalFilename());
        if (!IMAGE_EXTS.contains(ext)) throw new BizException("仅支持 jpg/png/jpeg 图片");
        if (file.getSize() > MAX_IMAGE_SIZE) throw new BizException("单张图片不能超过 2MB");
        String name = "badge-" + idGen.next() + "." + ext;
        try {
            Path dir = uploadRoot.resolve("badge");
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(name));
        } catch (Exception e) {
            throw new BizException("图片保存失败，请稍后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("url", "/api/files/badge/" + name);
        out.put("hint", "建议尺寸 148×40 像素，JPG/PNG/JPEG，≤2MB");
        return out;
    }

    // ==================== 校验与工具 ====================

    private Map<String, Object> detail(long id) {
        Map<String, Object> row = load(id);
        Map<String, Object> base = new LinkedHashMap<>(row);
        base.put("store_name", row.get("store_id") == null ? "" : storeName(SqlUtil.longOf(row.get("store_id"))));
        base.put("dish_count", dishCount(id));
        return rowView(base);
    }

    private Map<String, Object> dishView(Map<String, Object> r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
        m.put("dishCode", SqlUtil.str(r.get("dish_code")));
        m.put("dishName", r.get("dish_name"));
        m.put("unitName", SqlUtil.str(r.get("unit_name")));
        m.put("salePrice", r.get("sale_price"));
        m.put("memberPrice", r.get("member_price"));
        m.put("status", SqlUtil.intOf(r.get("status"), 1));
        return m;
    }

    /** 菜品的多规格名称汇总（选择菜品弹窗展示「规格」列） */
    private Map<Long, String> specSummaries(List<Map<String, Object>> rows) {
        Map<Long, String> out = new HashMap<>();
        if (rows.isEmpty()) return out;
        List<Object> ids = new ArrayList<>();
        for (Map<String, Object> r : rows) ids.add(SqlUtil.longOf(r.get("id")));
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        for (Map<String, Object> r : jdbc.queryForList("SELECT dish_id, spec_name FROM prod_dish_spec "
                + "WHERE tenant_id = ? AND dish_id IN (" + placeholders(ids.size()) + ") ORDER BY sort, id", args.toArray())) {
            long dishId = SqlUtil.longOf(r.get("dish_id"));
            String name = SqlUtil.str(r.get("spec_name"));
            out.merge(dishId, name, (a, b) -> a + "/" + b);
        }
        return out;
    }

    private int dishCount(long badgeId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dish_badge_relation r
                JOIN prod_dish d ON d.id = r.dish_id AND d.tenant_id = r.tenant_id AND d.deleted_flag = 0
                WHERE r.badge_id = ? AND r.tenant_id = ?
                """, Integer.class, badgeId, Ctx.tenantId());
        return count == null ? 0 : count;
    }

    private long targetStore(Map<String, Object> body) {
        if (storeScoped()) return requireStore();
        long storeId = SqlUtil.longOf(body.get("storeId"));
        if (storeId > 0) {
            Long count = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM sys_store WHERE tenant_id = ? AND id = ? AND deleted_flag = 0
                    """, Long.class, Ctx.tenantId(), storeId);
            if (count == null || count == 0) throw new BizException("门店不存在");
        }
        return storeId;
    }

    private String checkName(Object raw) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写角标名称");
        if (name.length() > MAX_NAME_LENGTH) throw new BizException("角标名称最多 " + MAX_NAME_LENGTH + " 个字");
        return name;
    }

    private int checkDisplayType(Object raw) {
        int type = SqlUtil.intOf(raw, 1);
        if (type != 1 && type != 2) throw new BizException("展示风格不正确，仅支持图片或文本");
        return type;
    }

    private String checkImage(int displayType, Object raw) {
        if (displayType == 2) return "";
        String url = SqlUtil.str(raw);
        if (url.isEmpty()) throw new BizException("图片风格必须上传角标图片");
        if (!url.startsWith("/") || !IMAGE_EXTS.contains(extOf(url))) {
            throw new BizException("角标图片格式不正确，仅支持 JPG/PNG/JPEG");
        }
        return url;
    }

    private void assertNameUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM dish_badge WHERE tenant_id = ? AND store_id = ? AND badge_name = ? "
                + "AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("角标名称已存在");
    }

    private Set<Long> categoryWithChildren(long categoryId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id FROM prod_category WHERE tenant_id = ? AND deleted_flag = 0
                """, Ctx.tenantId());
        Map<Long, List<Long>> children = new HashMap<>();
        for (Map<String, Object> r : rows) {
            children.computeIfAbsent(SqlUtil.longOf(r.get("parent_id")), k -> new ArrayList<>())
                    .add(SqlUtil.longOf(r.get("id")));
        }
        Set<Long> out = new HashSet<>();
        collect(categoryId, children, out);
        return out;
    }

    private void collect(long id, Map<Long, List<Long>> children, Set<Long> out) {
        if (!out.add(id)) return;
        for (Long child : children.getOrDefault(id, List.of())) collect(child, children, out);
    }

    private String storeName(long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT store_name FROM sys_store WHERE id = ? AND tenant_id = ?", storeId, Ctx.tenantId());
        return rows.isEmpty() ? "门店" : SqlUtil.str(rows.get(0).get("store_name"));
    }

    private Map<String, Object> load(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM dish_badge WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("角标不存在或已删除");
        return rows.get(0);
    }

    private void assertWritable(long storeId) {
        if (storeScoped() && storeId != requireStore()) {
            throw new BizException("总部下发的角标门店仅可查看");
        }
    }

    private boolean readOnly(long storeId) {
        return storeScoped() && storeId != requireStore();
    }

    private boolean storeScoped() {
        return Ctx.user() != null && Ctx.user().isStoreScoped();
    }

    private long requireStore() {
        long sid = Ctx.currentStoreId();
        if (sid <= 0) throw new BizException("请先选择门店");
        return sid;
    }

    private static String extOf(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('.');
        return i < 0 ? "" : name.substring(i + 1).toLowerCase();
    }

    private static String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(n, "?"));
    }
}
