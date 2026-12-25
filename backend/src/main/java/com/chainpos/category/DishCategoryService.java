package com.chainpos.category;

import com.chainpos.common.BizException;
import com.chainpos.common.Ctx;
import com.chainpos.common.IdGen;
import com.chainpos.common.SqlUtil;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DishCategoryService {
    private static final int MAX_LEVEL = 3;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public DishCategoryService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    public Map<String, Object> tree(Integer status, String keyword) {
        List<Map<String, Object>> rows = loadAllRows();
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        Map<Long, Integer> childrenCount = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            byId.put(id, row);
            long parentId = SqlUtil.longOf(row.get("parent_id"));
            childrenCount.merge(parentId, 1, Integer::sum);
        }
        Set<Long> disabled = new HashSet<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            if (effectivelyDisabled(id, byId)) disabled.add(id);
        }
        String kw = keyword == null ? "" : keyword.trim();
        Set<Long> kwKeep = null;
        if (!kw.isEmpty()) {
            kwKeep = new HashSet<>();
            for (Map<String, Object> row : rows) {
                if (SqlUtil.str(row.get("category_name")).contains(kw)) {
                    long cur = SqlUtil.longOf(row.get("id"));
                    while (cur > 0 && kwKeep.add(cur)) cur = parentOf(byId, cur);
                }
            }
        }
        Set<Long> keep = new HashSet<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            boolean statusPass = status == null || status < 0 || (status == 1 ? !disabled.contains(id) : disabled.contains(id));
            boolean kwPass = kwKeep == null || kwKeep.contains(id);
            if (statusPass && kwPass) keep.add(id);
        }
        for (Long id : new ArrayList<>(keep)) {
            long cur = parentOf(byId, id);
            while (cur > 0 && keep.add(cur)) cur = parentOf(byId, cur);
        }
        Map<Long, Integer> dishCounts = dishCounts();
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            if (!keep.contains(id)) continue;
            Map<String, Object> node = view(row, dishCounts.getOrDefault(id, 0),
                    childrenCount.getOrDefault(id, 0), disabled.contains(id));
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(id, node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            long id = SqlUtil.longOf(row.get("id"));
            Map<String, Object> node = nodes.get(id);
            if (node == null) continue;
            long parentId = SqlUtil.longOf(row.get("parent_id"));
            Map<String, Object> parent = parentId > 0 && parentId != id ? nodes.get(parentId) : null;
            if (parent == null) {
                roots.add(node);
            } else {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                children.add(node);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", roots);
        out.put("total", nodes.size());
        out.put("version", version());
        return out;
    }

    public Map<String, Object> create(Map<String, Object> body) {
        String name = checkName(body.get("categoryName"));
        long parentId = SqlUtil.longOf(body.get("parentId"));
        Integer sortNo = parseSort(body.get("sortNo"));
        long id = insert(name, parentId, sortNo, 1, 1);
        return detail(id);
    }

    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = loadRow(id);
        String name = checkName(body.get("categoryName"));
        long newParentId = SqlUtil.longOf(body.get("parentId"));
        if (newParentId == id) throw new BizException("上级分类不能选择自身");
        Map<String, Object> parent = newParentId > 0 ? loadRowOrNull(newParentId) : null;
        if (newParentId > 0 && parent == null) throw new BizException("上级分类不存在");
        if (newParentId > 0 && isDescendant(id, newParentId)) {
            throw new BizException("不能把分类移动到自己的子分类下");
        }
        assertNameUnique(name, newParentId, id);
        int level = parent == null ? 1 : SqlUtil.intOf(parent.get("category_level"), 1) + 1;
        int height = subtreeHeight(id);
        if (level + height - 1 > MAX_LEVEL) throw new BizException("最多支持三级分类");
        int sortNo = body.get("sortNo") == null || String.valueOf(body.get("sortNo")).isBlank()
                ? SqlUtil.intOf(row.get("sort"), 0) : Math.max(SqlUtil.intOf(body.get("sortNo"), 0), 0);
        String path = parent == null ? "0" : SqlUtil.str(parent.get("category_path")) + "/" + newParentId;
        jdbc.update("""
                UPDATE prod_category SET category_name = ?, parent_id = ?, category_level = ?, category_path = ?,
                    sort = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, name, newParentId, level, path, sortNo, id, Ctx.tenantId());
        refreshDescendants(id, level, path);
        Map<String, Object> out = detail(id);
        out.put("affectedDescendants", descendantCount(id));
        return out;
    }

    public Map<String, Object> updateStatus(long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确");
        Map<String, Object> row = loadRow(id);
        jdbc.update("UPDATE prod_category SET status = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                status, id, Ctx.tenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        if (status == 0) {
            out.put("affectedDescendants", descendantCount(id));
        } else {
            long parentId = SqlUtil.longOf(row.get("parent_id"));
            if (parentId > 0 && isEffectivelyDisabled(parentId)) {
                out.put("warning", "上级分类已停用，启用后仍不会在收银端展示");
            }
        }
        out.put("version", version());
        return out;
    }

    public void delete(long id) {
        loadRow(id);
        Long children = jdbc.queryForObject("""
                SELECT COUNT(*) FROM prod_category WHERE tenant_id = ? AND parent_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), id);
        Long dishes = jdbc.queryForObject("""
                SELECT COUNT(*) FROM prod_dish WHERE tenant_id = ? AND category_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), id);
        long childCount = children == null ? 0 : children;
        long dishCount = dishes == null ? 0 : dishes;
        if (childCount > 0 || dishCount > 0) {
            StringBuilder msg = new StringBuilder("该分类下有 ");
            if (childCount > 0) msg.append(childCount).append(" 个子分类");
            if (childCount > 0 && dishCount > 0) msg.append("、");
            if (dishCount > 0) msg.append(dishCount).append(" 个菜品");
            msg.append("，请先处理后再删除");
            throw new BizException(msg.toString());
        }
        jdbc.update("UPDATE prod_category SET deleted_flag = 1, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?",
                id, Ctx.tenantId());
    }

    public Map<String, Object> saveSort(Map<String, Object> body) {
        long parentId = SqlUtil.longOf(body.get("parentId"));
        List<Long> ids = new ArrayList<>();
        if (body.get("ids") instanceof List<?> list) {
            for (Object o : list) {
                long id = SqlUtil.longOf(o);
                if (id > 0 && !ids.contains(id)) ids.add(id);
            }
        }
        if (ids.isEmpty()) throw new BizException("请先调整分类顺序");
        String version = SqlUtil.str(body.get("version"));
        long current = version();
        if (!version.isEmpty() && !version.equals(String.valueOf(current))) {
            throw new BizException(409, "排序已被他人修改，请刷新后重试");
        }
        for (Long id : ids) {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT parent_id FROM prod_category WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                    """, id, Ctx.tenantId());
            if (rows.isEmpty()) throw new BizException("分类不存在或已删除，请刷新后重试");
            if (SqlUtil.longOf(rows.get(0).get("parent_id")) != parentId) {
                throw new BizException("仅支持同级排序");
            }
        }
        for (int i = 0; i < ids.size(); i++) {
            jdbc.update("""
                    UPDATE prod_category SET sort = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ? AND tenant_id = ? AND parent_id = ?
                    """, i + 1, ids.get(i), Ctx.tenantId(), parentId);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("version", version());
        out.put("savedCount", ids.size());
        return out;
    }

    public byte[] importTemplate() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("菜品分类");
            CellStyle headerStyle = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            Row header = sheet.createRow(0);
            String[] heads = {"分类名称（必填）", "上级分类名称（可空）", "排序号（可空）", "状态（可空，默认启用）"};
            for (int i = 0; i < heads.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(heads[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, 22 * 256);
            }
            Sheet note = wb.createSheet("填写说明");
            String[] notes = {
                    "1. 分类名称必填，2-20 个字；同一上级下不可重名。",
                    "2. 上级分类名称留空表示挂在一级分类（根）下；填写时需与已有分类名称一致。",
                    "3. 最多支持三级分类，超过三级的行会被跳过并计入失败明细。",
                    "4. 排序号留空时，自动排在同级末尾；只允许非负整数。",
                    "5. 状态留空默认启用，可填「启用」或「停用」。",
                    "6. 单次最多导入 500 条，文件大小不超过 5MB，仅支持 .xls/.xlsx。",
                    "7. 示例：热菜（上级留空）、炒菜（上级填「热菜」）。"
            };
            for (int i = 0; i < notes.length; i++) {
                note.createRow(i).createCell(0).setCellValue(notes[i]);
            }
            note.setColumnWidth(0, 90 * 256);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("导入模板生成失败，请稍后重试");
        }
    }

    public Map<String, Object> importFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择导入文件");
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!filename.endsWith(".xls") && !filename.endsWith(".xlsx")) {
            throw new BizException("请上传 .xls 或 .xlsx 文件");
        }
        if (file.getSize() > MAX_IMPORT_SIZE) throw new BizException("文件大小不能超过 5MB");
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = file.getInputStream(); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getNumberOfSheets() > 0 ? wb.getSheetAt(0) : null;
            if (sheet == null) throw new BizException("导入文件没有可读取的数据");
            int lastRow = sheet.getLastRowNum();
            if (lastRow < 1) throw new BizException("导入文件没有数据行，请先下载模板填写");
            if (lastRow > MAX_IMPORT_ROWS) throw new BizException("单次导入最多 500 条，请分批导入");
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String name = text(formatter, row, 0);
                String parentName = text(formatter, row, 1);
                String sortText = text(formatter, row, 2);
                String statusText = text(formatter, row, 3);
                if (name.isEmpty() && parentName.isEmpty() && sortText.isEmpty() && statusText.isEmpty()) continue;
                try {
                    String validName = checkName(name);
                    long parentId = parentIdByName(parentName);
                    Integer sortNo = sortText.isEmpty() ? null : parseSort(sortText);
                    int status = parseStatus(statusText);
                    insert(validName, parentId, sortNo, status, 3);
                    success++;
                } catch (BizException e) {
                    Map<String, Object> fail = new LinkedHashMap<>();
                    fail.put("row", r + 1);
                    fail.put("categoryName", name);
                    fail.put("reason", e.getMessage());
                    failures.add(fail);
                }
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException("文件格式或大小不符合要求，请下载模板后重新填写");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        out.put("version", version());
        return out;
    }

    private Map<String, Object> detail(long id) {
        Map<String, Object> row = loadRow(id);
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> item : loadAllRows()) byId.put(SqlUtil.longOf(item.get("id")), item);
        Long children = jdbc.queryForObject("""
                SELECT COUNT(*) FROM prod_category WHERE tenant_id = ? AND parent_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), id);
        Map<Long, Integer> dishCounts = dishCounts();
        return view(row, dishCounts.getOrDefault(id, 0), children == null ? 0 : children.intValue(),
                effectivelyDisabled(id, byId));
    }

    private long insert(String name, long parentId, Integer sortNo, int status, int source) {
        Map<String, Object> parent = parentId > 0 ? loadRowOrNull(parentId) : null;
        if (parentId > 0 && parent == null) throw new BizException("上级分类不存在");
        int level = parent == null ? 1 : SqlUtil.intOf(parent.get("category_level"), 1) + 1;
        if (level > MAX_LEVEL) throw new BizException("最多支持三级分类");
        assertNameUnique(name, parentId, null);
        int sort = sortNo == null ? nextSort(parentId) : sortNo;
        String path = parent == null ? "0" : SqlUtil.str(parent.get("category_path")) + "/" + parentId;
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO prod_category (id, tenant_id, category_code, category_name, category_type, parent_id,
                    category_level, category_path, source, sort, status, created_at, updated_at, deleted_flag)
                VALUES (?,?,?,?,1,?,?,?,?,?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0)
                """, id, Ctx.tenantId(), nextCode(), name, parentId, level, path, source, sort, status);
        return id;
    }

    private List<Map<String, Object>> loadAllRows() {
        return jdbc.queryForList("""
                SELECT id, parent_id, category_code, category_name, category_type, category_level,
                       category_path, source, sort, status
                FROM prod_category
                WHERE tenant_id = ? AND deleted_flag = 0
                ORDER BY sort, id
                """, Ctx.tenantId());
    }

    private Map<String, Object> loadRowOrNull(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM prod_category WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Map<String, Object> loadRow(long id) {
        Map<String, Object> row = loadRowOrNull(id);
        if (row == null) throw new BizException("分类不存在或已删除");
        return row;
    }

    private Map<String, Object> view(Map<String, Object> row, int dishCount, int childCount, boolean disabled) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", SqlUtil.longOf(row.get("id")));
        m.put("parentId", SqlUtil.longOf(row.get("parent_id")));
        m.put("categoryCode", row.get("category_code"));
        m.put("categoryName", row.get("category_name"));
        m.put("categoryType", SqlUtil.intOf(row.get("category_type"), 1));
        m.put("categoryLevel", SqlUtil.intOf(row.get("category_level"), 1));
        m.put("source", SqlUtil.intOf(row.get("source"), 1));
        m.put("sortNo", SqlUtil.intOf(row.get("sort"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1) == 1 ? 1 : 0);
        m.put("effectiveStatus", disabled ? 0 : 1);
        m.put("dishCount", dishCount);
        m.put("childCount", childCount);
        return m;
    }

    private long parentOf(Map<Long, Map<String, Object>> byId, long id) {
        Map<String, Object> row = byId.get(id);
        return row == null ? 0 : SqlUtil.longOf(row.get("parent_id"));
    }

    private boolean effectivelyDisabled(long id, Map<Long, Map<String, Object>> byId) {
        Set<Long> seen = new HashSet<>();
        long cur = id;
        while (cur > 0 && seen.add(cur)) {
            Map<String, Object> row = byId.get(cur);
            if (row == null) return false;
            if (SqlUtil.intOf(row.get("status"), 1) != 1) return true;
            cur = SqlUtil.longOf(row.get("parent_id"));
        }
        return false;
    }

    private boolean isEffectivelyDisabled(long id) {
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> row : loadAllRows()) byId.put(SqlUtil.longOf(row.get("id")), row);
        return effectivelyDisabled(id, byId);
    }

    private boolean isDescendant(long ancestorId, long nodeId) {
        Map<String, Object> node = loadRowOrNull(nodeId);
        if (node == null) return false;
        String path = SqlUtil.str(node.get("category_path"));
        if (path.isEmpty()) return false;
        for (String part : path.split("/")) {
            if (!part.isBlank() && SqlUtil.longOf(part) == ancestorId) return true;
        }
        return false;
    }

    private int subtreeHeight(long id) {
        return height(id, childrenMap(), new HashSet<>());
    }

    private int descendantCount(long id) {
        return countDescendants(id, childrenMap(), new HashSet<>());
    }

    private Map<Long, List<Long>> childrenMap() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, parent_id FROM prod_category WHERE tenant_id = ? AND deleted_flag = 0
                """, Ctx.tenantId());
        Map<Long, List<Long>> children = new HashMap<>();
        for (Map<String, Object> row : rows) {
            children.computeIfAbsent(SqlUtil.longOf(row.get("parent_id")), k -> new ArrayList<>())
                    .add(SqlUtil.longOf(row.get("id")));
        }
        return children;
    }

    private int countDescendants(long id, Map<Long, List<Long>> children, Set<Long> visiting) {
        if (!visiting.add(id)) return 0;
        int count = 0;
        for (Long child : children.getOrDefault(id, List.of())) {
            count += 1 + countDescendants(child, children, visiting);
        }
        visiting.remove(id);
        return count;
    }

    private int height(long id, Map<Long, List<Long>> children, Set<Long> visiting) {
        if (!visiting.add(id)) return 1;
        int max = 0;
        for (Long child : children.getOrDefault(id, List.of())) {
            max = Math.max(max, height(child, children, visiting));
        }
        visiting.remove(id);
        return max + 1;
    }

    private void refreshDescendants(long parentId, int parentLevel, String parentPath) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id FROM prod_category WHERE tenant_id = ? AND parent_id = ? AND deleted_flag = 0
                """, Ctx.tenantId(), parentId);
        for (Map<String, Object> row : rows) {
            long childId = SqlUtil.longOf(row.get("id"));
            int childLevel = parentLevel + 1;
            String childPath = parentPath + "/" + parentId;
            jdbc.update("""
                    UPDATE prod_category SET category_level = ?, category_path = ?, updated_at = CURRENT_TIMESTAMP
                    WHERE id = ? AND tenant_id = ?
                    """, childLevel, childPath, childId, Ctx.tenantId());
            refreshDescendants(childId, childLevel, childPath);
        }
    }

    private Map<Long, Integer> dishCounts() {
        Map<Long, Integer> counts = new HashMap<>();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT category_id, COUNT(*) AS cnt FROM prod_dish
                WHERE tenant_id = ? AND deleted_flag = 0 GROUP BY category_id
                """, Ctx.tenantId());
        for (Map<String, Object> row : rows) {
            counts.put(SqlUtil.longOf(row.get("category_id")), SqlUtil.intOf(row.get("cnt"), 0));
        }
        return counts;
    }

    private long version() {
        java.sql.Timestamp max = jdbc.queryForObject("""
                SELECT MAX(updated_at) FROM prod_category WHERE tenant_id = ? AND deleted_flag = 0
                """, java.sql.Timestamp.class, Ctx.tenantId());
        return max == null ? 0 : max.getTime();
    }

    private int nextSort(long parentId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort), 0) FROM prod_category
                WHERE tenant_id = ? AND parent_id = ? AND deleted_flag = 0
                """, Integer.class, Ctx.tenantId(), parentId);
        return (max == null ? 0 : max) + 1;
    }

    private String nextCode() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM prod_category WHERE tenant_id = ?",
                Long.class, Ctx.tenantId());
        long seq = (count == null ? 0 : count) + 1;
        while (true) {
            String code = String.format("C%04d", seq);
            Long exists = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM prod_category WHERE tenant_id = ? AND category_code = ?
                    """, Long.class, Ctx.tenantId(), code);
            if (exists == null || exists == 0) return code;
            seq++;
        }
    }

    private long parentIdByName(String parentName) {
        if (parentName.isBlank()) return 0;
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id FROM prod_category
                WHERE tenant_id = ? AND category_name = ? AND deleted_flag = 0
                ORDER BY category_level, id LIMIT 1
                """, Ctx.tenantId(), parentName);
        if (rows.isEmpty()) throw new BizException("上级分类「" + parentName + "」不存在");
        return SqlUtil.longOf(rows.get(0).get("id"));
    }

    private String checkName(Object value) {
        String name = SqlUtil.str(value);
        if (name.isEmpty()) throw new BizException("请输入分类名称");
        if (name.length() < 2 || name.length() > 20) throw new BizException("分类名称长度需为 2-20 个字");
        return name;
    }

    private Integer parseSort(Object value) {
        String text = SqlUtil.str(value);
        if (text.isEmpty()) return null;
        int sort = SqlUtil.intOf(text, -1);
        if (sort < 0) throw new BizException("排序号需为非负整数");
        return sort;
    }

    private int parseStatus(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty() || "启用".equals(value) || "1".equals(value)) return 1;
        if ("停用".equals(value) || "0".equals(value)) return 0;
        throw new BizException("状态值不正确，仅支持启用/停用");
    }

    private String text(DataFormatter formatter, Row row, int index) {
        Cell cell = row.getCell(index);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private void assertNameUnique(String name, long parentId, Long excludeId) {
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*) FROM prod_category
                WHERE tenant_id = ? AND parent_id = ? AND category_name = ? AND deleted_flag = 0
                """);
        List<Object> args = new ArrayList<>(List.of(Ctx.tenantId(), parentId, name));
        if (excludeId != null) {
            sql.append(" AND id <> ?");
            args.add(excludeId);
        }
        Long count = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        if (count != null && count > 0) throw new BizException("该分类名称已存在");
    }
}
