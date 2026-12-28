package com.chainpos.practice;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 做法设置：公共做法库（做法组 + 做法）。
 * 门店归属：store_id=0 为总部下发（门店只读），store_id>0 为门店自建。
 * 加价类型：0 不加 / 1 加价 / 2 减价（减价金额存正数，方向由类型决定）。
 */
@Service
public class PracticeService {
    private static final int MAX_IMPORT_ROWS = 500;
    private static final long MAX_IMPORT_SIZE = 5L * 1024 * 1024;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999.99");

    private final JdbcTemplate jdbc;
    private final IdGen idGen;

    public PracticeService(JdbcTemplate jdbc, IdGen idGen) {
        this.jdbc = jdbc;
        this.idGen = idGen;
    }

    static String addTypeName(int addType) {
        return switch (addType) {
            case 1 -> "加价";
            case 2 -> "减价";
            default -> "不加";
        };
    }

    // ==================== 做法组 ====================

    public Map<String, Object> groups(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        int statusFilter = SqlUtil.intOf(q.get("status"), -1);
        String keyword = SqlUtil.str(q.get("keyword"));

        StringBuilder where = new StringBuilder(" WHERE g.tenant_id = ? AND g.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND g.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND g.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (statusFilter >= 0) {
            where.append(" AND g.status = ?");
            args.add(statusFilter);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND g.group_name LIKE ?");
            args.add("%" + keyword + "%");
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT g.*, st.store_name,
                       (SELECT COUNT(*) FROM prod_practice p
                         WHERE p.tenant_id = g.tenant_id AND p.group_id = g.id AND p.deleted_flag = 0) AS practice_count
                FROM prod_practice_group g
                LEFT JOIN sys_store st ON st.id = g.store_id
                """ + where + " ORDER BY g.sort, g.id", args.toArray());

        List<Map<String, Object>> groups = new ArrayList<>();
        int total = 0;
        for (Map<String, Object> r : rows) {
            long storeId = SqlUtil.longOf(r.get("store_id"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(SqlUtil.longOf(r.get("id"))));
            m.put("storeId", storeId);
            m.put("storeName", storeId <= 0 ? "全部门店" : SqlUtil.str(r.get("store_name")));
            m.put("groupName", r.get("group_name"));
            m.put("allowModifyQty", SqlUtil.intOf(r.get("allow_modify_qty"), 0) == 1);
            m.put("sort", SqlUtil.intOf(r.get("sort"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("practiceCount", SqlUtil.intOf(r.get("practice_count"), 0));
            m.put("readOnly", readOnly(storeId));
            groups.add(m);
            total += SqlUtil.intOf(r.get("practice_count"), 0);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("groups", groups);
        out.put("total", total);
        out.put("scopeStoreId", scopeStore);
        out.put("addTypes", addTypes());
        if (!storeScoped()) {
            List<Map<String, Object>> stores = new ArrayList<>();
            for (Map<String, Object> s : jdbc.queryForList("""
                    SELECT id, store_name FROM sys_store WHERE tenant_id = ? AND deleted_flag = 0 ORDER BY id
                    """, Ctx.tenantId())) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("value", String.valueOf(SqlUtil.longOf(s.get("id"))));
                m.put("label", s.get("store_name"));
                stores.add(m);
            }
            out.put("stores", stores);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> createGroup(Map<String, Object> body) {
        long storeId = targetStore(body);
        String name = checkGroupName(body.get("groupName"));
        assertGroupNameUnique(name, storeId, null);
        long id = idGen.next();
        jdbc.update("""
                INSERT INTO prod_practice_group (id, tenant_id, store_id, group_name, allow_modify_qty, sort,
                    status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?)
                """, id, Ctx.tenantId(), storeId, name, boolOf(body.get("allowModifyQty")) ? 1 : 0,
                nextGroupSort(), 1, Ctx.userId(), Ctx.userId());
        return groupDetail(id);
    }

    @Transactional
    public Map<String, Object> updateGroup(long id, Map<String, Object> body) {
        Map<String, Object> row = loadGroup(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        String name = checkGroupName(body.get("groupName"));
        assertGroupNameUnique(name, SqlUtil.longOf(row.get("store_id")), id);
        jdbc.update("""
                UPDATE prod_practice_group SET group_name = ?, allow_modify_qty = ?, updated_by = ?,
                    updated_at = CURRENT_TIMESTAMP WHERE id = ? AND tenant_id = ?
                """, name, boolOf(body.get("allowModifyQty")) ? 1 : 0, Ctx.userId(), id, Ctx.tenantId());
        jdbc.update("UPDATE prod_practice SET practice_category = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE tenant_id = ? AND group_id = ?", name, Ctx.tenantId(), id);
        return groupDetail(id);
    }

    @Transactional
    public void deleteGroup(long id) {
        Map<String, Object> row = loadGroup(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM prod_practice WHERE tenant_id = ? AND group_id = ? AND deleted_flag = 0
                """, Long.class, Ctx.tenantId(), id);
        if (count != null && count > 0) throw new BizException("请先删除或转移组内做法");
        jdbc.update("UPDATE prod_practice_group SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    @Transactional
    public void sortGroups(List<Object> ids) {
        int sort = 0;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            sort++;
            jdbc.update("UPDATE prod_practice_group SET sort = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", sort, id, Ctx.tenantId());
        }
    }

    private Map<String, Object> groupDetail(long id) {
        Map<String, Object> row = loadGroup(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("storeId", SqlUtil.longOf(row.get("store_id")));
        m.put("groupName", row.get("group_name"));
        m.put("allowModifyQty", SqlUtil.intOf(row.get("allow_modify_qty"), 0) == 1);
        m.put("sort", SqlUtil.intOf(row.get("sort"), 0));
        m.put("status", SqlUtil.intOf(row.get("status"), 1));
        return m;
    }

    // ==================== 做法列表 ====================

    public Map<String, Object> list(Map<String, Object> q) {
        long scopeStore = storeScoped() ? requireStore() : 0L;
        long storeFilter = storeScoped() ? 0L : SqlUtil.longOf(q.get("storeId"));
        long groupId = SqlUtil.longOf(q.get("groupId"));
        int status = SqlUtil.intOf(q.get("status"), -1);
        String keyword = SqlUtil.str(q.get("keyword"));
        int page = Math.max(SqlUtil.intOf(q.get("page"), 1), 1);
        int size = SqlUtil.intOf(q.get("size"), 10);
        if (size < 1) size = 10;
        if (size > 200) size = 200;

        StringBuilder where = new StringBuilder(" WHERE p.tenant_id = ? AND p.deleted_flag = 0");
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        if (storeScoped()) {
            where.append(" AND p.store_id IN (0, ?)");
            args.add(scopeStore);
        } else if (storeFilter > 0) {
            where.append(" AND p.store_id IN (0, ?)");
            args.add(storeFilter);
        }
        if (groupId > 0) {
            where.append(" AND p.group_id = ?");
            args.add(groupId);
        }
        if (status >= 0) {
            where.append(" AND p.status = ?");
            args.add(status);
        }
        if (!keyword.isEmpty()) {
            where.append(" AND (p.practice_name LIKE ? OR p.pos_code LIKE ?)");
            args.add("%" + keyword + "%");
            args.add("%" + keyword + "%");
        }

        String from = """
                FROM prod_practice p
                LEFT JOIN prod_practice_group g ON g.id = p.group_id AND g.tenant_id = p.tenant_id
                LEFT JOIN sys_store st ON st.id = p.store_id
                """ + where;
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, args.toArray());

        String orderBy = orderBy(SqlUtil.str(q.get("sortField")), SqlUtil.str(q.get("sortOrder")).toLowerCase(), groupId > 0);
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT p.*, g.group_name, g.deleted_flag AS group_deleted, st.store_name " + from
                        + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> r : rows) ids.add(SqlUtil.longOf(r.get("id")));
        Map<Long, Integer> refs = refCounts(ids);

        List<Map<String, Object>> records = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            long pid = SqlUtil.longOf(r.get("id"));
            long storeId = SqlUtil.longOf(r.get("store_id"));
            int addType = SqlUtil.intOf(r.get("add_type"), 0);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(pid));
            m.put("storeId", storeId);
            m.put("storeName", storeId <= 0 ? "全部门店" : SqlUtil.str(r.get("store_name")));
            m.put("groupId", String.valueOf(SqlUtil.longOf(r.get("group_id"))));
            m.put("groupName", SqlUtil.intOf(r.get("group_deleted"), 0) == 1
                    ? "已删除分组" : SqlUtil.str(r.get("group_name")));
            m.put("practiceName", r.get("practice_name"));
            m.put("addType", addType);
            m.put("addTypeName", addTypeName(addType));
            m.put("addAmount", r.get("add_amount"));
            m.put("posCode", SqlUtil.str(r.get("pos_code")));
            m.put("groupSort", SqlUtil.intOf(r.get("group_sort"), 0));
            m.put("globalSort", SqlUtil.intOf(r.get("global_sort"), 0));
            m.put("status", SqlUtil.intOf(r.get("status"), 1));
            m.put("refCount", refs.getOrDefault(pid, 0));
            m.put("readOnly", readOnly(storeId));
            m.put("updatedAt", r.get("updated_at"));
            records.add(m);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", total == null ? 0 : total);
        out.put("page", page);
        out.put("size", size);
        return out;
    }

    private String orderBy(String field, String order, boolean inGroup) {
        String column = switch (field) {
            case "practiceName" -> "p.practice_name";
            case "groupName" -> "g.group_name";
            case "addType" -> "p.add_type";
            case "addAmount" -> "p.add_amount";
            case "posCode" -> "p.pos_code";
            case "status" -> "p.status";
            default -> "";
        };
        String direction = "desc".equals(order) ? "DESC" : "ASC";
        if (!column.isEmpty() && ("asc".equals(order) || "desc".equals(order))) {
            return column + " " + direction + ", p.id";
        }
        return inGroup ? "p.group_sort, p.id" : "p.global_sort, p.group_sort, p.id";
    }

    // ==================== 做法新增 / 修改 ====================

    @Transactional
    public Map<String, Object> batchCreate(Map<String, Object> body) {
        long storeId = targetStore(body);
        List<?> items = body.get("items") instanceof List<?> list ? list : List.of();
        if (items.isEmpty()) throw new BizException("请至少录入一行做法");
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        int row = 0;
        for (Object o : items) {
            row++;
            if (!(o instanceof Map<?, ?> raw)) continue;
            Map<String, Object> item = new LinkedHashMap<>();
            raw.forEach((k, v) -> item.put(String.valueOf(k), v));
            try {
                createOne(item, storeId, null);
                success++;
            } catch (BizException e) {
                failures.add(fail(row, SqlUtil.str(item.get("practiceName")), e.getMessage()));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body) {
        Map<String, Object> row = loadPractice(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        long groupId = SqlUtil.longOf(body.get("groupId"));
        if (groupId <= 0) groupId = SqlUtil.longOf(row.get("group_id"));
        Map<String, Object> group = loadGroup(groupId);
        assertWritable(SqlUtil.longOf(group.get("store_id")));

        String name = checkPracticeName(body.get("practiceName"));
        assertPracticeNameUnique(name, groupId, id);
        int addType = checkAddType(body.get("addType"));
        BigDecimal amount = checkAmount(addType, body.get("addAmount"));
        String posCode = checkPosCode(body.get("posCode"), id);
        int status = SqlUtil.intOf(body.get("status"), SqlUtil.intOf(row.get("status"), 1)) == 0 ? 0 : 1;
        int groupSort = groupId == SqlUtil.longOf(row.get("group_id"))
                ? SqlUtil.intOf(row.get("group_sort"), 0) : nextGroupPracticeSort(groupId);

        jdbc.update("""
                UPDATE prod_practice SET group_id = ?, practice_category = ?, practice_name = ?, add_type = ?,
                    add_amount = ?, pos_code = ?, group_sort = ?, status = ?, updated_by = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND tenant_id = ?
                """, groupId, SqlUtil.str(group.get("group_name")), name, addType, amount, posCode,
                groupSort, status, Ctx.userId(), id, Ctx.tenantId());

        boolean nameChanged = !name.equals(SqlUtil.str(row.get("practice_name")));
        boolean amountChanged = addType != SqlUtil.intOf(row.get("add_type"), 0)
                || amount.compareTo(SqlUtil.dec(row.get("add_amount"), BigDecimal.ZERO)) != 0;
        if (nameChanged || (amountChanged && boolOf(body.get("syncDishAmount")))) {
            syncDishItems(id, nameChanged, amountChanged && boolOf(body.get("syncDishAmount")), name, addType, amount);
        }
        return practiceDetail(id);
    }

    @Transactional
    public Map<String, Object> updateStatus(long id, Integer status) {
        Map<String, Object> row = loadPractice(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        if (status == null || (status != 0 && status != 1)) throw new BizException("状态值不正确，仅支持启用/停用");
        jdbc.update("UPDATE prod_practice SET status = ?, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", status, Ctx.userId(), id, Ctx.tenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", String.valueOf(id));
        out.put("status", status);
        return out;
    }

    @Transactional
    public void delete(long id, boolean force) {
        Map<String, Object> row = loadPractice(id);
        assertWritable(SqlUtil.longOf(row.get("store_id")));
        int refs = refCounts(List.of(id)).getOrDefault(id, 0);
        if (refs > 0 && !force) {
            throw new BizException("该做法已被 " + refs + " 个菜品引用，删除后菜品将不再展示，建议改为停用");
        }
        if (refs > 0) {
            jdbc.update("DELETE FROM prod_dish_practice_item WHERE tenant_id = ? AND practice_id = ?",
                    Ctx.tenantId(), id);
        }
        jdbc.update("UPDATE prod_practice SET deleted_flag = 1, updated_by = ?, updated_at = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND tenant_id = ?", Ctx.userId(), id, Ctx.tenantId());
    }

    @Transactional
    public Map<String, Object> batchDelete(List<Object> ids) {
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        int row = 0;
        for (Object raw : ids) {
            row++;
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            try {
                delete(id, false);
                success++;
            } catch (BizException e) {
                failures.add(fail(row, practiceName(id), e.getMessage()));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("successCount", success);
        out.put("failCount", failures.size());
        out.put("failures", failures);
        return out;
    }

    @Transactional
    public void sortGlobal(List<Object> ids) {
        int sort = 0;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            sort++;
            jdbc.update("UPDATE prod_practice SET global_sort = ?, sort = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND tenant_id = ?", sort, sort, id, Ctx.tenantId());
        }
    }

    @Transactional
    public void sortInGroup(long groupId, List<Object> ids) {
        loadGroup(groupId);
        int sort = 0;
        for (Object raw : ids) {
            long id = SqlUtil.longOf(raw);
            if (id <= 0) continue;
            sort++;
            jdbc.update("UPDATE prod_practice SET group_sort = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ? AND group_id = ? AND tenant_id = ?", sort, id, groupId, Ctx.tenantId());
        }
    }

    private void createOne(Map<String, Object> item, long storeId, Long forceGroupId) {
        long groupId = forceGroupId != null ? forceGroupId : SqlUtil.longOf(item.get("groupId"));
        if (groupId <= 0) throw new BizException("请选择做法分组");
        Map<String, Object> group = loadGroup(groupId);
        assertWritable(SqlUtil.longOf(group.get("store_id")));
        String name = checkPracticeName(item.get("practiceName"));
        assertPracticeNameUnique(name, groupId, null);
        int addType = checkAddType(item.get("addType"));
        BigDecimal amount = checkAmount(addType, item.get("addAmount"));
        String posCode = checkPosCode(item.get("posCode"), null);
        int status = SqlUtil.intOf(item.get("status"), 1) == 0 ? 0 : 1;
        int globalSort = nextGlobalSort();
        long groupStore = SqlUtil.longOf(group.get("store_id"));
        long ownerStore = groupStore > 0 ? groupStore : storeId;
        jdbc.update("""
                INSERT INTO prod_practice (id, tenant_id, store_id, group_id, practice_category, practice_name,
                    add_type, add_amount, pos_code, group_sort, global_sort, sort, status, created_by, updated_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, idGen.next(), Ctx.tenantId(), ownerStore, groupId, SqlUtil.str(group.get("group_name")),
                name, addType, amount, posCode, nextGroupPracticeSort(groupId), globalSort, globalSort,
                status, Ctx.userId(), Ctx.userId());
    }

    private void syncDishItems(long practiceId, boolean nameChanged, boolean amountChanged,
                               String name, int addType, BigDecimal amount) {
        if (nameChanged) {
            jdbc.update("UPDATE prod_dish_practice_item SET practice_name = ? WHERE tenant_id = ? AND practice_id = ?",
                    name, Ctx.tenantId(), practiceId);
        }
        if (amountChanged) {
            jdbc.update("UPDATE prod_dish_practice_item SET add_type = ?, add_amount = ? "
                    + "WHERE tenant_id = ? AND practice_id = ?", addType, amount, Ctx.tenantId(), practiceId);
        }
    }

    private Map<String, Object> practiceDetail(long id) {
        Map<String, Object> row = loadPractice(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(id));
        m.put("groupId", String.valueOf(SqlUtil.longOf(row.get("group_id"))));
        m.put("practiceName", row.get("practice_name"));
        m.put("addType", SqlUtil.intOf(row.get("add_type"), 0));
        m.put("addAmount", row.get("add_amount"));
        m.put("posCode", SqlUtil.str(row.get("pos_code")));
        m.put("status", SqlUtil.intOf(row.get("status"), 1));
        return m;
    }

    // ==================== 导入 ====================

    public byte[] template() {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("做法导入");
            CellStyle head = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            head.setFont(font);
            String[] heads = {"做法分组*", "做法名称*", "加价类型", "加价金额", "点菜宝编码", "状态"};
            Row h = sheet.createRow(0);
            for (int i = 0; i < heads.length; i++) {
                Cell c = h.createCell(i);
                c.setCellValue(heads[i]);
                c.setCellStyle(head);
                sheet.setColumnWidth(i, 18 * 256);
            }
            Row demo = sheet.createRow(1);
            demo.createCell(0).setCellValue("辣度");
            demo.createCell(1).setCellValue("微微辣");
            demo.createCell(2).setCellValue("不加");
            demo.createCell(3).setCellValue("0");
            demo.createCell(4).setCellValue("LD09");
            demo.createCell(5).setCellValue("启用");

            Sheet note = wb.createSheet("填写说明");
            String[] notes = {
                    "1. 做法分组、做法名称为必填项；分组不存在时默认自动创建。",
                    "2. 做法名称在同一分组内唯一，重复行会被跳过。",
                    "3. 加价类型可填「不加」「加价」「减价」，留空默认不加。",
                    "4. 加价/减价时金额必须大于 0，保留两位小数，上限 99999.99；不加时金额按 0 处理。",
                    "5. 点菜宝编码选填，同一商户内不可重复。",
                    "6. 状态可填「启用」或「停用」，留空默认启用。",
                    "7. 单次最多导入 500 条，文件不超过 5MB，仅支持 .xls/.xlsx。"
            };
            for (int i = 0; i < notes.length; i++) note.createRow(i).createCell(0).setCellValue(notes[i]);
            note.setColumnWidth(0, 90 * 256);
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BizException("导入模板生成失败，请稍后重试");
        }
    }

    @Transactional
    public Map<String, Object> importFile(MultipartFile file, boolean autoCreateGroup, Long storeIdParam) {
        if (file == null || file.isEmpty()) throw new BizException("请先选择导入文件");
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!filename.endsWith(".xls") && !filename.endsWith(".xlsx")) throw new BizException("请上传 .xls 或 .xlsx 文件");
        if (file.getSize() > MAX_IMPORT_SIZE) throw new BizException("文件大小不能超过 5MB");
        Map<String, Object> scope = new LinkedHashMap<>();
        if (storeIdParam != null) scope.put("storeId", storeIdParam);
        long storeId = targetStore(scope);
        int success = 0;
        int createdGroups = 0;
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
                String groupName = text(formatter, row, 0);
                String name = text(formatter, row, 1);
                if (groupName.isEmpty() && name.isEmpty()) continue;
                try {
                    if (groupName.isEmpty()) throw new BizException("做法分组不能为空");
                    if (name.isEmpty()) throw new BizException("做法名称不能为空");
                    Map<String, Object> group = findGroupByName(groupName, storeId);
                    if (group == null) {
                        if (!autoCreateGroup) throw new BizException("分组「" + groupName + "」不存在");
                        long gid = idGen.next();
                        jdbc.update("""
                                INSERT INTO prod_practice_group (id, tenant_id, store_id, group_name, allow_modify_qty,
                                    sort, status, created_by, updated_by)
                                VALUES (?,?,?,?,0,?,1,?,?)
                                """, gid, Ctx.tenantId(), storeId, groupName, nextGroupSort(),
                                Ctx.userId(), Ctx.userId());
                        createdGroups++;
                        group = loadGroup(gid);
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("practiceName", name);
                    item.put("addType", parseAddType(text(formatter, row, 2)));
                    item.put("addAmount", text(formatter, row, 3));
                    item.put("posCode", text(formatter, row, 4));
                    item.put("status", parseStatus(text(formatter, row, 5)));
                    createOne(item, storeId, SqlUtil.longOf(group.get("id")));
                    success++;
                } catch (BizException e) {
                    failures.add(fail(r + 1, name, e.getMessage()));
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
        out.put("createdGroups", createdGroups);
        out.put("failures", failures);
        return out;
    }

    private Map<String, Object> findGroupByName(String name, long storeId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM prod_practice_group WHERE tenant_id = ? AND store_id = ? AND group_name = ?
                  AND deleted_flag = 0 ORDER BY id
                """, Ctx.tenantId(), storeId, name);
        if (!rows.isEmpty()) return rows.get(0);
        if (storeId > 0) {
            rows = jdbc.queryForList("""
                    SELECT * FROM prod_practice_group WHERE tenant_id = ? AND store_id = 0 AND group_name = ?
                      AND deleted_flag = 0 ORDER BY id
                    """, Ctx.tenantId(), name);
            if (!rows.isEmpty()) return rows.get(0);
        }
        return null;
    }

    private String text(DataFormatter formatter, Row row, int index) {
        Cell cell = row.getCell(index);
        return cell == null ? "" : formatter.formatCellValue(cell).trim();
    }

    private int parseAddType(String text) {
        if (text.isEmpty()) return 0;
        return switch (text) {
            case "加价", "add" -> 1;
            case "减价", "reduce" -> 2;
            case "不加", "none" -> 0;
            default -> throw new BizException("加价类型「" + text + "」不正确，应为不加/加价/减价");
        };
    }

    private int parseStatus(String text) {
        if (text.isEmpty()) return 1;
        if ("启用".equals(text) || "1".equals(text)) return 1;
        if ("停用".equals(text) || "0".equals(text)) return 0;
        throw new BizException("状态「" + text + "」不正确，应为启用/停用");
    }

    // ==================== 校验与工具 ====================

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

    private String checkGroupName(Object raw) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写做法分组名称");
        if (name.length() > 20) throw new BizException("做法分组名称不能超过 20 个字");
        return name;
    }

    private String checkPracticeName(Object raw) {
        String name = SqlUtil.str(raw);
        if (name.isEmpty()) throw new BizException("请填写做法名称");
        if (name.length() > 20) throw new BizException("做法名称「" + name + "」不能超过 20 个字");
        return name;
    }

    private int checkAddType(Object raw) {
        int addType = SqlUtil.intOf(raw, 0);
        if (addType < 0 || addType > 2) throw new BizException("加价类型不正确，仅支持不加/加价/减价");
        return addType;
    }

    private BigDecimal checkAmount(int addType, Object raw) {
        if (addType == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = SqlUtil.dec(raw, null);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("加价/减价金额必须大于 0");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) throw new BizException("加价金额不能超过 99999.99");
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String checkPosCode(Object raw, Long excludeId) {
        String code = SqlUtil.str(raw);
        if (code.isEmpty()) return "";
        if (code.length() > 32) throw new BizException("点菜宝编码不能超过 32 个字符");
        String sql = "SELECT COUNT(*) FROM prod_practice WHERE tenant_id = ? AND pos_code = ? AND deleted_flag = 0"
                + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), code)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), code, excludeId);
        if (count != null && count > 0) throw new BizException("点菜宝编码「" + code + "」已存在");
        return code;
    }

    private void assertGroupNameUnique(String name, long storeId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM prod_practice_group WHERE tenant_id = ? AND store_id = ? "
                + "AND group_name = ? AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), storeId, name, excludeId);
        if (count != null && count > 0) throw new BizException("分组名称「" + name + "」已存在");
    }

    private void assertPracticeNameUnique(String name, long groupId, Long excludeId) {
        String sql = "SELECT COUNT(*) FROM prod_practice WHERE tenant_id = ? AND group_id = ? "
                + "AND practice_name = ? AND deleted_flag = 0" + (excludeId == null ? "" : " AND id <> ?");
        Long count = excludeId == null
                ? jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), groupId, name)
                : jdbc.queryForObject(sql, Long.class, Ctx.tenantId(), groupId, name, excludeId);
        if (count != null && count > 0) throw new BizException("分组内已存在做法「" + name + "」");
    }

    private int nextGroupSort() {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(sort), 0) FROM prod_practice_group WHERE tenant_id = ?
                """, Integer.class, Ctx.tenantId());
        return (max == null ? 0 : max) + 1;
    }

    private int nextGlobalSort() {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(global_sort), 0) FROM prod_practice WHERE tenant_id = ?
                """, Integer.class, Ctx.tenantId());
        return (max == null ? 0 : max) + 1;
    }

    private int nextGroupPracticeSort(long groupId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(group_sort), 0) FROM prod_practice WHERE tenant_id = ? AND group_id = ?
                """, Integer.class, Ctx.tenantId(), groupId);
        return (max == null ? 0 : max) + 1;
    }

    private Map<Long, Integer> refCounts(List<Long> ids) {
        Map<Long, Integer> out = new LinkedHashMap<>();
        if (ids.isEmpty()) return out;
        List<Object> args = new ArrayList<>();
        args.add(Ctx.tenantId());
        args.addAll(ids);
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT i.practice_id, COUNT(DISTINCT g.dish_id) AS ref_count
                FROM prod_dish_practice_item i
                JOIN prod_dish_practice_group g ON g.id = i.group_id AND g.tenant_id = i.tenant_id
                WHERE i.tenant_id = ? AND i.practice_id IN (""" + placeholders(ids.size()) + ") GROUP BY i.practice_id",
                args.toArray())) {
            out.put(SqlUtil.longOf(r.get("practice_id")), SqlUtil.intOf(r.get("ref_count"), 0));
        }
        return out;
    }

    private List<Map<String, Object>> addTypes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i <= 2; i++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("value", i);
            m.put("label", addTypeName(i));
            out.add(m);
        }
        return out;
    }

    private Map<String, Object> fail(int row, String name, String reason) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("row", row);
        f.put("practiceName", name);
        f.put("reason", reason);
        return f;
    }

    private String practiceName(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT practice_name FROM prod_practice WHERE id = ? AND tenant_id = ?
                """, id, Ctx.tenantId());
        return rows.isEmpty() ? "" : SqlUtil.str(rows.get(0).get("practice_name"));
    }

    private Map<String, Object> loadGroup(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT * FROM prod_practice_group WHERE id = ? AND tenant_id = ? AND deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("做法分组不存在或已删除");
        return rows.get(0);
    }

    private Map<String, Object> loadPractice(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT p.*, g.group_name FROM prod_practice p
                LEFT JOIN prod_practice_group g ON g.id = p.group_id AND g.tenant_id = p.tenant_id
                WHERE p.id = ? AND p.tenant_id = ? AND p.deleted_flag = 0
                """, id, Ctx.tenantId());
        if (rows.isEmpty()) throw new BizException("做法不存在或已删除");
        return rows.get(0);
    }

    private void assertWritable(long storeId) {
        if (storeScoped() && storeId != requireStore()) {
            throw new BizException("总部下发的做法门店仅可查看");
        }
    }

    private boolean readOnly(long storeId) {
        return storeScoped() && storeId != requireStore();
    }

    private boolean boolOf(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        String s = String.valueOf(v);
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private boolean storeScoped() {
        return Ctx.user() != null && Ctx.user().isStoreScoped();
    }

    private long requireStore() {
        long sid = Ctx.currentStoreId();
        if (sid <= 0) throw new BizException("请先选择门店");
        return sid;
    }

    private static String placeholders(int n) {
        return String.join(",", java.util.Collections.nCopies(n, "?"));
    }
}
