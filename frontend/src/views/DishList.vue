<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>菜品资料</h2>
        <p>共 {{ total }} 个菜品 · 维护菜品档案、做法与多规格，收银端与扫码点餐按此取数</p>
      </div>
    </div>

    <div class="dish-layout">
      <aside class="panel cat-panel">
        <div class="cat-title">菜品分类</div>
        <div class="cat-item" :class="{ active: activeCategory === '' }" @click="selectCategory('')">全部分类</div>
        <el-tree ref="treeRef" :data="categoryTree" node-key="id" highlight-current
                 :props="{ label: 'categoryName', children: 'children' }" :expand-on-click-node="false"
                 default-expand-all @node-click="(n: any) => selectCategory(String(n.id))">
          <template #default="{ data }">
            <span class="tree-label">{{ data.categoryName }}</span>
          </template>
        </el-tree>
        <div v-if="!categoryTree.length" class="cat-empty">暂无分类，请先到菜品分类添加</div>
      </aside>

      <section class="panel dish-main">
        <div class="toolbar row-one">
          <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate(1)">新增菜品</el-button>
          <el-button type="primary" :disabled="!canCreate" @click="openCreate(2)">新增套餐</el-button>
          <el-dropdown :disabled="!canBatch || !selection.length" @command="onBatchCommand">
            <el-button :disabled="!canBatch || !selection.length">批量操作<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="edit">批量编辑</el-dropdown-item>
                <el-dropdown-item command="practice">批量关联做法</el-dropdown-item>
                <el-dropdown-item command="sort">菜品排序</el-dropdown-item>
                <el-dropdown-item command="price">批量改价</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <el-dropdown :disabled="!canImage" @command="openImageImport">
            <el-button :disabled="!canImage">批量导入图片<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="dish">菜品图片</el-dropdown-item>
                <el-dropdown-item command="banner">平板大图</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <el-dropdown :disabled="!canImport && !canExport" @command="onImportExport">
            <el-button :disabled="!canImport && !canExport">菜品导入/导出<el-icon class="el-icon--right"><ArrowDown /></el-icon></el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="import" :disabled="!canImport">导入菜品</el-dropdown-item>
                <el-dropdown-item command="export" :disabled="!canExport">导出菜品</el-dropdown-item>
                <el-dropdown-item command="template" :disabled="!canImport">下载导入模板</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <el-button :icon="Delete" :disabled="!canDelete || !selection.length" @click="batchRemove">删除</el-button>
          <div class="spacer" />
          <el-select v-model="dishType" style="width: 130px" @change="search">
            <el-option label="全部类型" :value="0" />
            <el-option label="普通菜品" :value="1" />
            <el-option label="套餐" :value="2" />
            <el-option label="押金/虚拟" :value="3" />
            <el-option label="称重菜" :value="4" />
          </el-select>
          <el-select v-model="statusFilter" style="width: 110px" @change="search">
            <el-option label="全部" :value="-1" />
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </div>
        <div class="toolbar row-two">
          <el-input v-model="keyword" placeholder="请输入查询信息" clearable style="width: 280px"
                    @keyup.enter="search" />
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button type="primary" plain @click="advancedOpen = !advancedOpen">高级查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <span class="muted" style="font-size: 12px">已选 {{ selection.length }} 项</span>
        </div>
        <div v-if="advancedOpen" class="adv-panel">
          <div class="adv-item">
            <span>售价区间</span>
            <el-input-number v-model="adv.priceMin" :min="0" :precision="2" :controls="false" placeholder="最低"
                             style="width: 110px" />
            <span class="muted">—</span>
            <el-input-number v-model="adv.priceMax" :min="0" :precision="2" :controls="false" placeholder="最高"
                             style="width: 110px" />
          </div>
          <div class="adv-item">
            <span>做法</span>
            <el-select v-model="adv.hasPractice" style="width: 110px">
              <el-option label="不限" value="" />
              <el-option label="有做法" :value="1" />
              <el-option label="无做法" :value="0" />
            </el-select>
          </div>
          <div class="adv-item">
            <span>多规格</span>
            <el-select v-model="adv.multiSpec" style="width: 110px">
              <el-option label="不限" value="" />
              <el-option label="有多规格" :value="1" />
              <el-option label="无规格" :value="0" />
            </el-select>
          </div>
          <div class="adv-item">
            <span>创建时间</span>
            <el-date-picker v-model="adv.createdFrom" type="date" value-format="YYYY-MM-DD" placeholder="开始"
                            style="width: 140px" />
            <span class="muted">—</span>
            <el-date-picker v-model="adv.createdTo" type="date" value-format="YYYY-MM-DD" placeholder="结束"
                            style="width: 140px" />
          </div>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button @click="resetAdv">清空条件</el-button>
        </div>

        <div class="table-wrap">
          <el-table ref="tableRef" v-loading="loading" :data="rows" stripe row-key="id"
                    @selection-change="(s: any[]) => selection = s" @sort-change="onSortChange">
            <el-table-column type="selection" width="46" fixed="left" />
            <el-table-column label="序号" width="60" fixed="left">
              <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="dishCode" label="菜品编码" width="120" sortable="custom" fixed="left" />
            <el-table-column label="菜品图片" width="80" align="center">
              <template #default="{ row }">
                <el-image v-if="row.imageUrl" :src="row.imageUrl" fit="cover"
                          :preview-src-list="[row.imageUrl]" preview-teleported class="dish-thumb" />
                <span v-else class="thumb-empty">无图</span>
              </template>
            </el-table-column>
            <el-table-column label="菜品名称" min-width="190" prop="dishName" sortable="custom">
              <template #default="{ row }">
                <div class="name-cell">
                  <el-tag v-if="row.dishType === 2" type="danger" size="small" effect="dark" class="combo-tag">套</el-tag>
                  <span class="dish-name">{{ row.dishName }}</span>
                  <el-tag v-if="row.storeId > 0" size="small" effect="plain" type="info">门店自建</el-tag>
                  <el-tag v-if="row.hqLocked" size="small" effect="plain" type="warning">总部锁定</el-tag>
                </div>
                <div v-if="row.description" class="muted desc-line">{{ row.description }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="categoryName" label="菜品分类" width="120" sortable="custom">
              <template #default="{ row }">{{ row.categoryName || '—' }}</template>
            </el-table-column>
            <el-table-column prop="unitName" label="单位" width="70" sortable="custom">
              <template #default="{ row }">{{ row.unitName || '—' }}</template>
            </el-table-column>
            <el-table-column label="规格" width="110">
              <template #default="{ row }">
                <span v-if="row.specSummary" class="ellipsis" :title="row.specSummary">{{ row.specSummary }}</span>
                <span v-else class="muted">—</span>
              </template>
            </el-table-column>
            <el-table-column prop="pinyinCode" label="检索码" width="100" sortable="custom">
              <template #default="{ row }">{{ row.pinyinCode || '—' }}</template>
            </el-table-column>
            <el-table-column prop="salePrice" label="售价" width="100" sortable="custom">
              <template #default="{ row }">
                <span v-if="row.marketPrice" class="muted">时价</span>
                <span v-else class="price">¥{{ money(row.salePrice) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="memberPrice" label="会员价" width="100" sortable="custom">
              <template #default="{ row }">¥{{ money(row.memberPrice) }}</template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="90" sortable="custom">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="190" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="!canUpdate" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" :disabled="!canDelete || !!row.hqLocked" @click="removeOne(row)">删除</el-button>
                <el-button link :type="row.status === 1 ? 'warning' : 'success'" :disabled="!canStatus || !!row.hqLocked"
                           @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
            <template #empty><el-empty description="暂无菜品" :image-size="80" /></template>
          </el-table>
        </div>
        <div class="pager">
          <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                         background @size-change="load" @current-change="load" />
        </div>
      </section>
    </div>

    <DishFormDrawer v-model="drawerVisible" :dish-id="editingId" :default-type="defaultType"
                    :categories="categoryTree" @saved="onSaved" />

    <PracticePickerDialog v-model="batchPracticeVisible" :exclude-names="[]" @confirm="submitBatchPractice" />

    <el-drawer v-model="batchEditVisible" title="批量编辑" size="760px" :close-on-click-modal="false">
      <div class="batch-mode">
        <el-radio-group v-model="batch.mode">
          <el-radio-button value="selected">按所选菜品编辑</el-radio-button>
          <el-radio-button value="category">按分类编辑</el-radio-button>
        </el-radio-group>
        <span class="muted" style="font-size: 12px">
          {{ batch.mode === 'category' ? '将影响所选分类及其子分类下的全部菜品' : `已选择 ${selection.length} 个菜品` }}
        </span>
      </div>
      <el-form v-if="batch.mode === 'category'" label-width="90px" style="margin-bottom: 10px">
        <el-form-item label="分类">
          <el-tree-select v-model="batch.categoryId" :data="categoryOptions" check-strictly filterable
                          placeholder="请选择分类" style="width: 100%" />
        </el-form-item>
      </el-form>
      <div class="group-title">菜品信息</div>
      <div class="batch-grid">
        <div v-for="f in batchInfoFields" :key="f.key" class="batch-field">
          <el-checkbox v-model="batch.checks[f.key]">{{ f.label }}</el-checkbox>
          <div class="batch-control">
            <el-tree-select v-if="f.type === 'category'" v-model="batch.values[f.key]" :data="categoryOptions"
                            check-strictly filterable size="small" style="width: 100%" :disabled="!batch.checks[f.key]" />
            <el-select v-else-if="f.type === 'select'" v-model="batch.values[f.key]" size="small"
                       style="width: 100%" :disabled="!batch.checks[f.key]">
              <el-option v-for="o in f.options" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
            <el-input v-else-if="f.type === 'text'" v-model="batch.values[f.key]" size="small"
                      :disabled="!batch.checks[f.key]" />
            <el-input-number v-else v-model="batch.values[f.key]" :min="0" :precision="f.precision ?? 2"
                             :controls="false" size="small" style="width: 100%"
                             :disabled="!batch.checks[f.key]" />
          </div>
        </div>
      </div>
      <div class="group-title">菜品属性</div>
      <div class="batch-attrs">
        <div v-for="a in attrDefs" :key="a.key" class="batch-attr">
          <el-checkbox v-model="batch.checks[a.key]" />
          <span>{{ a.label }}</span>
          <el-switch v-model="batch.values[a.key]" size="small" :disabled="!batch.checks[a.key]" />
        </div>
        <div class="batch-attr">
          <el-checkbox v-model="batch.checks.status" />
          <span>启用 / 停用</span>
          <el-switch v-model="batch.values.status" size="small" :active-value="1" :inactive-value="0"
                     :disabled="!batch.checks.status" />
        </div>
      </div>
      <div class="group-title">售卖信息</div>
      <div class="batch-field" style="max-width: 100%">
        <el-checkbox v-model="batch.checks.saleDate">售卖日期</el-checkbox>
        <div class="batch-control">
          <el-radio-group v-model="batch.values.saleDateType" size="small" :disabled="!batch.checks.saleDate">
            <el-radio-button :value="0">不限</el-radio-button>
            <el-radio-button :value="1">指定时间</el-radio-button>
          </el-radio-group>
          <div v-if="batch.values.saleDateType === 1" style="display: flex; gap: 8px; margin-top: 8px">
            <el-date-picker v-model="batch.values.saleStart" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                            placeholder="开始时间" :disabled="!batch.checks.saleDate" style="flex: 1" />
            <el-date-picker v-model="batch.values.saleEnd" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                            placeholder="结束时间" :disabled="!batch.checks.saleDate" style="flex: 1" />
          </div>
        </div>
      </div>
      <template #footer>
        <el-button @click="batchEditVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchSaving" @click="submitBatchEdit">保存</el-button>
      </template>
    </el-drawer>

    <el-dialog v-model="priceVisible" title="批量改价" width="720px" :close-on-click-modal="false">
      <div class="batch-mode">
        <el-radio-group v-model="price.mode">
          <el-radio-button value="fixed">设固定值</el-radio-button>
          <el-radio-button value="percent">按比例调整</el-radio-button>
        </el-radio-group>
        <template v-if="price.mode === 'percent'">
          <el-radio-group v-model="price.direction" size="small">
            <el-radio-button value="up">上调</el-radio-button>
            <el-radio-button value="down">下调</el-radio-button>
          </el-radio-group>
          <el-input-number v-model="price.percent" :min="0" :max="100" :precision="2" size="small"
                           style="width: 110px" />
          <span class="muted">%</span>
        </template>
      </div>
      <div v-if="price.mode === 'fixed'" class="batch-grid" style="margin-top: 12px">
        <div v-for="f in priceFields" :key="f.key" class="batch-field">
          <el-checkbox v-model="price.checks[f.key]">{{ f.label }}</el-checkbox>
          <div class="batch-control">
            <el-input-number v-model="price.values[f.key]" :min="0" :precision="2"
                             :controls="false" size="small" style="width: 100%" :disabled="!price.checks[f.key]" />
          </div>
        </div>
      </div>
      <el-alert v-else type="info" :closable="false" show-icon style="margin-top: 12px"
                title="售价、会员价 1/2/3 将按同一比例调整，结果保留两位小数" />
      <div v-if="pricePreview.length" style="margin-top: 12px">
        <div class="group-title">改价对比（{{ pricePreview.length }} 个菜品）</div>
        <el-table :data="pricePreview" size="small" max-height="260">
          <el-table-column prop="dishName" label="菜品" min-width="140" />
          <el-table-column v-for="f in priceFields" :key="f.key" :label="f.label" width="130">
            <template #default="{ row }">
              <template v-if="row.after[f.key] !== undefined">
                <span class="muted">¥{{ money(row.before[f.key]) }}</span>
                <span style="margin: 0 4px">→</span>
                <span class="price">¥{{ money(row.after[f.key]) }}</span>
              </template>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <el-button @click="priceVisible = false">取消</el-button>
        <el-button :loading="priceLoading" @click="previewPrice">预览对比</el-button>
        <el-button type="primary" :loading="priceLoading" :disabled="!pricePreview.length" @click="applyPrice">
          确认改价
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="sortVisible" title="菜品排序" width="560px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 10px"
                title="同一分类内独立排序，调整后点餐端按此顺序展示" />
      <el-table :data="sortRows" size="small" max-height="360">
        <el-table-column type="index" label="序号" width="64" />
        <el-table-column prop="dishName" label="菜品名称" min-width="150" />
        <el-table-column prop="dishCode" label="编码" width="110" />
        <el-table-column label="调整" width="120">
          <template #default="{ $index }">
            <el-button link :disabled="$index === 0" @click="moveSort($index, -1)">上移</el-button>
            <el-button link :disabled="$index === sortRows.length - 1" @click="moveSort($index, 1)">下移</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="sortVisible = false">取消</el-button>
        <el-button type="primary" :loading="sortSaving" @click="submitSort">保存排序</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="菜品导入" width="560px" :close-on-click-modal="false">
      <div style="margin-bottom: 10px">请选择导入文件(.xls/.xlsx)：</div>
      <div style="display: flex; gap: 10px; align-items: center">
        <el-input :model-value="importFileLabel" readonly placeholder="未选择文件" />
        <el-button :icon="FolderOpened" :disabled="importing" @click="importInput?.click()">…</el-button>
      </div>
      <input ref="importInput" type="file" accept=".xls,.xlsx" style="display: none" @change="onImportFileChange" />
      <div class="muted" style="font-size: 12px; line-height: 1.8; margin-top: 10px">
        文件不超过 5MB，单次最多 500 条；编码重复、分类不存在、必填为空的行会跳过并计入失败明细。
      </div>
      <template #footer>
        <el-button :loading="templateLoading" :disabled="importing" @click="downloadTemplate">下载导入模板</el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="doImport">开始导入</el-button>
        <el-button :disabled="importing" @click="importVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="imageVisible" :title="imageType === 'banner' ? '批量导入平板大图' : '批量导入菜品图片'"
               width="560px" :close-on-click-modal="false">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px"
                title="按菜品编码命名文件名，或打包为 zip 上传；已有图片将被覆盖" />
      <div style="display: flex; gap: 10px; align-items: center">
        <el-input :model-value="imageFileLabel" readonly placeholder="未选择文件" />
        <el-button :icon="FolderOpened" :disabled="imageImporting" @click="imageInput?.click()">…</el-button>
      </div>
      <input ref="imageInput" type="file" accept=".zip,image/jpeg,image/png,image/webp" style="display: none"
             @change="onImageImportChange" />
      <div class="muted" style="font-size: 12px; line-height: 1.8; margin-top: 10px">
        支持 zip 打包（≤50MB）；单张 ≤2MB，仅支持 jpg/png/webp；未匹配到菜品编码的文件会计入失败清单。
      </div>
      <template #footer>
        <el-button type="primary" :loading="imageImporting" :disabled="!imageFile" @click="doImageImport">开始导入</el-button>
        <el-button :disabled="imageImporting" @click="imageVisible = false">取消</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resultVisible" title="导入结果" width="640px">
      <div style="margin-bottom: 10px">
        成功 <b style="color: var(--success)">{{ result.successCount }}</b> 条，失败
        <b style="color: var(--danger)">{{ result.failCount }}</b> 条
      </div>
      <el-table v-if="result.failures?.length" :data="result.failures" size="small" max-height="320">
        <el-table-column prop="row" label="行号" width="70">
          <template #default="{ row }">{{ row.row || '—' }}</template>
        </el-table-column>
        <el-table-column prop="dishCode" label="编码/文件" width="150">
          <template #default="{ row }">{{ row.dishCode || row.fileName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="失败原因" />
      </el-table>
      <div v-else class="muted">全部导入成功</div>
      <template #footer>
        <el-button type="primary" @click="resultVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowDown, Delete, FolderOpened, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import DishFormDrawer from './dish/DishFormDrawer.vue'
import PracticePickerDialog from './dish/PracticePickerDialog.vue'

const user = useUserStore()

const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const dishType = ref(0)
const statusFilter = ref(1)
const activeCategory = ref('')
const categoryTree = ref<any[]>([])
const selection = ref<any[]>([])
const advancedOpen = ref(false)
const adv = reactive<any>({ priceMin: undefined, priceMax: undefined, hasPractice: '', multiSpec: '', createdFrom: '', createdTo: '' })
const sortField = ref('')
const sortOrder = ref('')

const drawerVisible = ref(false)
const editingId = ref<number | null>(null)
const defaultType = ref(1)

const treeRef = ref<any>(null)
const tableRef = ref<any>(null)

const canCreate = computed(() => user.hasPerm('basic:dish:create'))
const canUpdate = computed(() => user.hasPerm('basic:dish:update'))
const canDelete = computed(() => user.hasPerm('basic:dish:delete'))
const canStatus = computed(() => user.hasPerm('basic:dish:status'))
const canBatch = computed(() => user.hasPerm('basic:dish:batch'))
const canImport = computed(() => user.hasPerm('basic:dish:import'))
const canExport = computed(() => user.hasPerm('basic:dish:export'))
const canImage = computed(() => user.hasPerm('basic:dish:image'))
const canSort = computed(() => user.hasPerm('basic:dish:sort'))
const canPrice = computed(() => user.hasPerm('basic:dish:price'))

const attrDefs = [
  { key: 'discountable', label: '可折扣' },
  { key: 'kitchenPrint', label: '厨打标记' },
  { key: 'labelPrint', label: '打印标签' },
  { key: 'points', label: '积分' },
  { key: 'minCharge', label: '计低消' },
  { key: 'giftable', label: '可赠送' },
  { key: 'marketPrice', label: '时价菜' },
  { key: 'stock', label: '计库存' },
  { key: 'scanDineIn', label: '扫码限堂食' },
  { key: 'recommend', label: '推荐菜' },
  { key: 'weigh', label: '称重菜' },
  { key: 'directSale', label: '直销商品' },
  { key: 'serviceFee', label: '收服务费' },
  { key: 'multiEat', label: '一菜多吃' },
  { key: 'giftPay', label: '赠金结账' }
]

const categoryOptions = computed(() => {
  const build = (nodes: any[]): any[] => (nodes || []).map((n) => ({
    value: String(n.id), label: n.categoryName,
    children: n.children?.length ? build(n.children) : undefined
  }))
  return build(categoryTree.value)
})

function money(v: any) {
  const n = Number(v || 0)
  return n.toFixed(2)
}

function buildParams() {
  return {
    categoryId: activeCategory.value || undefined,
    dishType: dishType.value || undefined,
    status: statusFilter.value,
    keyword: keyword.value.trim() || undefined,
    priceMin: adv.priceMin ?? undefined,
    priceMax: adv.priceMax ?? undefined,
    hasPractice: adv.hasPractice === '' ? undefined : adv.hasPractice,
    multiSpec: adv.multiSpec === '' ? undefined : adv.multiSpec,
    createdFrom: adv.createdFrom || undefined,
    createdTo: adv.createdTo || undefined,
    sortField: sortField.value || undefined,
    sortOrder: sortOrder.value || undefined,
    page: pageNum.value,
    size: pageSize.value
  }
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/dishes', { params: buildParams() })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  try {
    const data: any = await http.get('/dish-categories', { params: { status: 1 } })
    categoryTree.value = data.records || []
  } catch {
    categoryTree.value = []
  }
}

function selectCategory(id: string) {
  activeCategory.value = id
  if (!id) treeRef.value?.setCurrentKey(null)
  search()
}

function search() {
  pageNum.value = 1
  load()
}

function resetAdv() {
  adv.priceMin = undefined
  adv.priceMax = undefined
  adv.hasPractice = ''
  adv.multiSpec = ''
  adv.createdFrom = ''
  adv.createdTo = ''
}

function reset() {
  keyword.value = ''
  dishType.value = 0
  statusFilter.value = 1
  activeCategory.value = ''
  sortField.value = ''
  sortOrder.value = ''
  resetAdv()
  treeRef.value?.setCurrentKey(null)
  search()
}

function onSortChange({ prop, order }: any) {
  if (!order) {
    sortField.value = ''
    sortOrder.value = ''
  } else {
    sortField.value = prop
    sortOrder.value = order === 'ascending' ? 'asc' : 'desc'
  }
  search()
}

function openCreate(type: number) {
  editingId.value = null
  defaultType.value = type
  drawerVisible.value = true
}

function openEdit(row: any) {
  editingId.value = Number(row.id)
  defaultType.value = Number(row.dishType || 1)
  drawerVisible.value = true
}

function onSaved() {
  load()
  loadCategories()
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  if (next === 0) {
    try {
      await ElMessageBox.confirm(`确认停用菜品「${row.dishName}」吗？停用后各终端不再展示。`, '停用确认',
        { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    await http.patch(`/dishes/${row.id}/status`, { status: next })
    ElMessage.success(next === 1 ? '已启用' : '已停用')
    load()
  } catch {
    // 统一错误提示
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除菜品「${row.dishName}」吗？删除后不可恢复。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/dishes/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // 统一错误提示
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除选中的 ${selection.value.length} 个菜品吗？`, '批量删除', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/dishes/batch', { data: { ids: selection.value.map((r) => Number(r.id)) } })
    showResult(data.successCount, data.failCount, (data.failures || []).map((f: any) => ({
      row: '—', dishCode: f.dishName, reason: `${f.dishName || f.id}：${f.reason}`
    })))
    load()
    loadCategories()
  } catch {
    // 统一错误提示
  }
}

function showResult(successCount: number, failCount: number, failures: any[]) {
  result.successCount = Number(successCount || 0)
  result.failCount = Number(failCount || 0)
  result.failures = failures || []
  resultVisible.value = true
}

// ============ 批量操作 ============
const batchEditVisible = ref(false)
const batchSaving = ref(false)
const batchPracticeVisible = ref(false)
const batch = reactive<any>({
  mode: 'selected', categoryId: '', checks: {}, values: {}
})

const batchInfoFields = [
  { key: 'categoryId', label: '菜品分类', type: 'category' },
  { key: 'salePrice', label: '菜品售价', type: 'number' },
  { key: 'memberPrice1', label: '会员价1', type: 'number' },
  { key: 'memberPrice2', label: '会员价2', type: 'number' },
  { key: 'memberPrice3', label: '会员价3', type: 'number' },
  { key: 'costPrice', label: '成本', type: 'number', precision: 4 },
  { key: 'commissionType', label: '提成方式', type: 'select', options: [
    { label: '无', value: 0 }, { label: '按金额', value: 1 }, { label: '按比例', value: 2 }] },
  { key: 'commissionValue', label: '提成比例', type: 'number' },
  { key: 'packFeeType', label: '收打包费', type: 'select', options: [
    { label: '统一收取', value: 1 }, { label: '不收取', value: 0 }, { label: '按份收取', value: 2 }] },
  { key: 'planId', label: '出品方案', type: 'select', options: [
    { label: '无', value: 0 }, { label: '标准出品', value: 1 }, { label: '单独出品', value: 2 }] },
  { key: 'financeCategory', label: '财务分类', type: 'text' }
]

const priceFields = [
  { key: 'salePrice', label: '菜品售价' },
  { key: 'memberPrice1', label: '会员价1' },
  { key: 'memberPrice2', label: '会员价2' },
  { key: 'memberPrice3', label: '会员价3' }
]

function resetBatch() {
  batch.mode = 'selected'
  batch.categoryId = ''
  batch.checks = {}
  batch.values = { saleDateType: 0 }
  for (const f of batchInfoFields) {
    if (f.type === 'select') batch.values[f.key] = f.options?.[0]?.value
    else if (f.type === 'category') batch.values[f.key] = ''
    else if (f.type === 'text') batch.values[f.key] = ''
    else batch.values[f.key] = 0
  }
  for (const a of attrDefs) batch.values[a.key] = true
  batch.values.status = 1
}

function onBatchCommand(cmd: string) {
  if (cmd === 'edit') {
    if (!canBatch.value) return
    resetBatch()
    batchEditVisible.value = true
  } else if (cmd === 'practice') {
    if (!canBatch.value) return
    batchPracticeVisible.value = true
  } else if (cmd === 'sort') {
    if (!canSort.value) return
    openSort()
  } else if (cmd === 'price') {
    if (!canPrice.value) return
    openPrice()
  }
}

async function submitBatchEdit() {
  if (batch.mode === 'selected' && !selection.value.length) {
    ElMessage.warning('请先勾选要编辑的菜品')
    return
  }
  const fields: any = {}
  for (const f of batchInfoFields) {
    if (!batch.checks[f.key]) continue
    fields[f.key] = f.type === 'category' ? Number(batch.values[f.key] || 0) : batch.values[f.key]
  }
  for (const a of attrDefs) {
    if (batch.checks[a.key]) fields[a.key] = !!batch.values[a.key]
  }
  if (batch.checks.status) fields.status = Number(batch.values.status) === 1 ? 1 : 0
  if (batch.checks.categoryId && !batch.values.categoryId) {
    ElMessage.warning('请选择要覆盖的菜品分类')
    return
  }
  if (batch.checks.saleDate && batch.values.saleDateType === 1
      && (!batch.values.saleStart || !batch.values.saleEnd)) {
    ElMessage.warning('请填写售卖起止时间')
    return
  }
  if (batch.checks.saleDate) {
    fields.saleDateType = batch.values.saleDateType
    if (batch.values.saleDateType === 1) {
      fields.saleStart = batch.values.saleStart
      fields.saleEnd = batch.values.saleEnd
    }
  }
  if (!Object.keys(fields).length) {
    ElMessage.warning('请勾选需要覆盖的字段')
    return
  }
  batchSaving.value = true
  try {
    const body: any = {
      mode: batch.mode,
      ids: selection.value.map((r) => Number(r.id)),
      categoryId: batch.mode === 'category' ? Number(batch.categoryId || 0) : 0,
      fields
    }
    const data: any = await http.put('/dishes/batch-update', body)
    ElMessage.success(`已更新 ${data.updatedCount} 个菜品`)
    if (data.skippedCount > 0) {
      showResult(data.updatedCount, data.skippedCount, (data.skipped || []).map((f: any) => ({
        row: '—', dishCode: f.dishName, reason: f.reason
      })))
    }
    batchEditVisible.value = false
    load()
  } catch {
    // 统一错误提示
  } finally {
    batchSaving.value = false
  }
}

async function submitBatchPractice(list: any[]) {
  let groupName = '做法'
  try {
    const res = await ElMessageBox.prompt('请输入做法组名称', '批量关联做法', {
      inputValue: '做法', inputPattern: /\S+/, inputErrorMessage: '请输入做法组名称'
    })
    groupName = String(res.value || '做法')
  } catch {
    return
  }
  try {
    const ids = selection.value.map((r) => Number(r.id))
    const data: any = await http.post('/dishes/batch-practice', {
      ids, practiceIds: list.map((p) => Number(p.id)), groupName
    })
    ElMessage.success(`已关联 ${data.updatedCount} 个菜品`)
    load()
  } catch {
    // 统一错误提示
  }
}

// ============ 批量改价 ============
const priceVisible = ref(false)
const priceLoading = ref(false)
const pricePreview = ref<any[]>([])
const price = reactive<any>({ mode: 'fixed', direction: 'up', percent: 10, checks: {}, values: {} })

function openPrice() {
  price.mode = 'fixed'
  price.direction = 'down'
  price.percent = 10
  price.checks = {}
  price.values = {}
  for (const f of priceFields) price.values[f.key] = 0
  pricePreview.value = []
  priceVisible.value = true
}

function priceBody(preview: boolean) {
  const body: any = {
    ids: selection.value.map((r) => Number(r.id)),
    mode: price.mode, direction: price.direction, percent: price.percent, preview
  }
  if (price.mode === 'fixed') {
    for (const f of priceFields) {
      if (price.checks[f.key]) body[f.key] = price.values[f.key]
    }
  }
  return body
}

async function previewPrice() {
  if (price.mode === 'fixed' && !priceFields.some((f) => price.checks[f.key])) {
    ElMessage.warning('请勾选要修改的价格字段')
    return
  }
  priceLoading.value = true
  try {
    const data: any = await http.post('/dishes/batch-price', priceBody(true))
    pricePreview.value = data.changes || []
    if (!pricePreview.value.length) ElMessage.warning('没有可改价的菜品')
  } catch {
    pricePreview.value = []
  } finally {
    priceLoading.value = false
  }
}

async function applyPrice() {
  priceLoading.value = true
  try {
    await http.post('/dishes/batch-price', priceBody(false))
    ElMessage.success('改价成功')
    priceVisible.value = false
    load()
  } catch {
    // 统一错误提示
  } finally {
    priceLoading.value = false
  }
}

// ============ 排序 ============
const sortVisible = ref(false)
const sortSaving = ref(false)
const sortRows = ref<any[]>([])

function openSort() {
  if (!selection.value.length) return
  const categoryIds = new Set(selection.value.map((r) => Number(r.categoryId)))
  if (categoryIds.size > 1) {
    ElMessage.warning('仅支持同一分类内排序，请选择同一分类的菜品')
    return
  }
  sortRows.value = selection.value.map((r) => ({ id: r.id, dishName: r.dishName, dishCode: r.dishCode }))
  sortVisible.value = true
}

function moveSort(index: number, offset: number) {
  const list = sortRows.value
  const target = index + offset
  if (target < 0 || target >= list.length) return
  const [item] = list.splice(index, 1)
  list.splice(target, 0, item)
}

async function submitSort() {
  sortSaving.value = true
  try {
    await http.put('/dishes/sort', {
      ids: sortRows.value.map((r) => Number(r.id)),
      categoryId: Number(selection.value[0]?.categoryId || 0)
    })
    ElMessage.success('排序已保存')
    sortVisible.value = false
    load()
  } catch {
    // 统一错误提示
  } finally {
    sortSaving.value = false
  }
}

// ============ 导入/导出 ============
const importVisible = ref(false)
const importing = ref(false)
const templateLoading = ref(false)
const importFile = ref<File | null>(null)
const importFileLabel = ref('')
const importInput = ref<HTMLInputElement | null>(null)
const resultVisible = ref(false)
const result = reactive<{ successCount: number; failCount: number; failures: any[] }>({
  successCount: 0, failCount: 0, failures: []
})

const imageVisible = ref(false)
const imageImporting = ref(false)
const imageType = ref<'dish' | 'banner'>('dish')
const imageFile = ref<File | null>(null)
const imageFileLabel = ref('')
const imageInput = ref<HTMLInputElement | null>(null)

function onImportExport(cmd: string) {
  if (cmd === 'import') openImport()
  else if (cmd === 'export') exportDishes()
  else if (cmd === 'template') downloadTemplate()
}

function openImport() {
  importFile.value = null
  importFileLabel.value = ''
  if (importInput.value) importInput.value.value = ''
  importVisible.value = true
}

function onImportFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (!file.name.toLowerCase().endsWith('.xls') && !file.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.warning('请上传 .xls 或 .xlsx 文件')
    input.value = ''
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('文件不能超过 5MB')
    input.value = ''
    return
  }
  importFile.value = file
  importFileLabel.value = file.name
}

async function downloadTemplate() {
  templateLoading.value = true
  try {
    const blob: any = await http.get('/dishes/import-template', { responseType: 'blob' })
    saveBlob(blob, '菜品资料导入模板.xlsx')
  } catch {
    // 统一错误提示
  } finally {
    templateLoading.value = false
  }
}

async function doImport() {
  if (!importFile.value) return
  importing.value = true
  try {
    const fd = new FormData()
    fd.append('file', importFile.value)
    const data: any = await http.post('/dishes/import', fd)
    importVisible.value = false
    showResult(data.successCount, data.failCount, data.failures || [])
    load()
    loadCategories()
  } catch {
    // 统一错误提示
  } finally {
    importing.value = false
  }
}

async function exportDishes() {
  try {
    const params: any = buildParams()
    delete params.page
    delete params.size
    const blob: any = await http.get('/dishes/export', { params, responseType: 'blob' })
    saveBlob(blob, '菜品资料.xlsx')
  } catch {
    // 统一错误提示
  }
}

function saveBlob(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  a.click()
  URL.revokeObjectURL(url)
}

function openImageImport(type: string) {
  imageType.value = type === 'banner' ? 'banner' : 'dish'
  imageFile.value = null
  imageFileLabel.value = ''
  if (imageInput.value) imageInput.value.value = ''
  imageVisible.value = true
}

function onImageImportChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  imageFile.value = file
  imageFileLabel.value = file.name
}

async function doImageImport() {
  if (!imageFile.value) return
  imageImporting.value = true
  try {
    const fd = new FormData()
    fd.append('file', imageFile.value)
    const data: any = await http.post(`/dishes/import-images?type=${imageType.value}`, fd)
    imageVisible.value = false
    showResult(data.successCount, data.failCount, data.failures || [])
    load()
  } catch {
    // 统一错误提示
  } finally {
    imageImporting.value = false
  }
}

onMounted(() => {
  loadCategories()
  load()
})
</script>

<style scoped>
.dish-layout { display: flex; gap: 14px; align-items: flex-start; }
.cat-panel { width: 220px; padding: 12px 10px; flex-shrink: 0; min-height: 520px; }
.cat-title { font-weight: 600; padding: 4px 8px 10px; font-size: 14px; }
.cat-item {
  padding: 8px 10px; border-radius: 6px; cursor: pointer; color: var(--text);
}
.cat-item:hover { background: #f6f8fc; }
.cat-item.active { background: #fff1e8; color: var(--brand); font-weight: 600; }
.cat-empty { color: var(--muted); font-size: 12px; padding: 14px 8px; line-height: 1.7; }
.tree-label { font-size: 13px; }
.dish-main { flex: 1; min-width: 0; padding: 14px 16px 0; }
.row-one, .row-two { margin-bottom: 10px; }
.adv-panel {
  display: flex; flex-wrap: wrap; gap: 12px 20px; align-items: center; background: #fafbfe;
  border: 1px solid var(--line); border-radius: 8px; padding: 10px 14px; margin-bottom: 12px;
}
.adv-item { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.dish-thumb { width: 46px; height: 46px; border-radius: 6px; cursor: pointer; }
.thumb-empty {
  display: inline-grid; place-items: center; width: 46px; height: 46px; border-radius: 6px;
  background: #f4f6fa; color: var(--muted); font-size: 11px;
}
.name-cell { display: flex; align-items: center; gap: 6px; }
.combo-tag { font-size: 11px; padding: 0 4px; height: 18px; }
.dish-name { font-weight: 500; }
.desc-line { font-size: 12px; margin-top: 2px; }
.ellipsis { display: inline-block; max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.price { color: var(--brand); font-weight: 600; }
.batch-mode { display: flex; align-items: center; gap: 14px; margin-bottom: 12px; flex-wrap: wrap; }
.group-title {
  font-size: 14px; font-weight: 600; margin: 14px 0 10px; padding-left: 9px; position: relative;
}
.group-title::before {
  content: ''; position: absolute; left: 0; top: 2px; width: 3px; height: 14px; border-radius: 2px;
  background: var(--brand);
}
.batch-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 18px; }
.batch-field { display: flex; align-items: center; gap: 8px; }
.batch-control { flex: 1; min-width: 0; }
.batch-attrs { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px 16px; }
.batch-attr { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.batch-attr .el-checkbox { margin-right: 0; }
</style>
