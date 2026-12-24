<template>
  <div>
    <!-- 月度概览：固定本月 vs 上月，不受下方筛选影响 -->
    <el-card shadow="never" class="month-card">
      <div class="month-head">
        <span class="month-title">{{ monthTitle }} 月度概览</span>
        <span class="muted month-tip">与上月对比，不受下方筛选条件影响</span>
      </div>
      <el-row :gutter="16">
        <el-col :span="8">
          <div class="month-item">
            <div class="stat-label">本月收入</div>
            <div class="stat-value income">{{ formatMoney(monthStat.income) }}</div>
            <div class="month-diff" :class="diffOf(monthStat.income, monthStat.prevIncome, true).cls">
              较上月 {{ diffOf(monthStat.income, monthStat.prevIncome, true).text }}
            </div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="month-item">
            <div class="stat-label">本月支出</div>
            <div class="stat-value expense">{{ formatMoney(monthStat.expense) }}</div>
            <div class="month-diff" :class="diffOf(monthStat.expense, monthStat.prevExpense, false).cls">
              较上月 {{ diffOf(monthStat.expense, monthStat.prevExpense, false).text }}
            </div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="month-item">
            <div class="stat-label">本月结余</div>
            <div class="stat-value" :class="monthBalance >= 0 ? 'income' : 'expense'">
              {{ formatMoney(monthBalance) }}
            </div>
            <div class="month-diff" :class="diffOf(monthBalance, monthPrevBalance, true).cls">
              较上月 {{ diffOf(monthBalance, monthPrevBalance, true).text }}
            </div>
          </div>
        </el-col>
      </el-row>
    </el-card>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">收入合计</div>
          <div class="stat-value income">{{ formatMoney(stat.totalIncome) }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">支出合计</div>
          <div class="stat-value expense">{{ formatMoney(stat.totalExpense) }}</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card shadow="never">
          <div class="stat-label">结余</div>
          <div class="stat-value" :class="Number(stat.balance) >= 0 ? 'income' : 'expense'">
            {{ formatMoney(stat.balance) }}
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 筛选区 -->
    <el-card shadow="never" class="filter-card">
      <el-form :inline="true" :model="filters">
        <el-form-item label="类型">
          <el-select v-model="filters.type" placeholder="全部" clearable style="width: 110px">
            <el-option label="收入" :value="1" />
            <el-option label="支出" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="filters.categoryId" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="item in filterCategories"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
            @change="activeQuick = ''"
          />
        </el-form-item>
        <el-form-item label="快捷">
          <el-button-group>
            <el-button :type="activeQuick === 'month' ? 'primary' : 'default'" @click="setQuickRange('month')">
              本月
            </el-button>
            <el-button
              :type="activeQuick === 'lastMonth' ? 'primary' : 'default'"
              @click="setQuickRange('lastMonth')"
            >
              上月
            </el-button>
            <el-button :type="activeQuick === 'week' ? 'primary' : 'default'" @click="setQuickRange('week')">
              近7天
            </el-button>
            <el-button :type="activeQuick === 'year' ? 'primary' : 'default'" @click="setQuickRange('year')">
              本年
            </el-button>
          </el-button-group>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input
            v-model="filters.keyword"
            placeholder="备注或股票代码"
            clearable
            style="width: 160px"
            @input="onKeywordInput"
            @keyup.enter="onSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="onSearch">查询</el-button>
          <el-button @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 列表 -->
    <el-card shadow="never">
      <div class="toolbar">
        <el-button v-permission="'fin:record:add'" type="primary" @click="openCreate">新增记录</el-button>
        <el-button v-permission="'fin:record:add'" @click="openBatch">批量记账</el-button>
        <el-button v-permission="'fin:record:add'" @click="openImport">导入 CSV</el-button>
        <el-button v-permission="'fin:record:export'" :loading="exporting" @click="onExport(false)">
          导出 Excel
        </el-button>
        <el-button
          v-permission="'fin:record:export'"
          :disabled="!selectedIds.length"
          :loading="exporting"
          @click="onExport(true)"
        >
          导出选中
        </el-button>
        <el-button
          v-permission="'fin:record:batch'"
          type="danger"
          plain
          :disabled="!selectedIds.length"
          @click="onBatchDelete"
        >
          批量删除<span v-if="selectedIds.length">（{{ selectedIds.length }}）</span>
        </el-button>
      </div>
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="rows"
        border
        stripe
        @selection-change="onSelectionChange"
        @sort-change="onSortChange"
      >
        <el-table-column type="selection" width="48" />
        <el-table-column prop="recordDate" label="日期" width="110" sortable="custom" />
        <el-table-column label="类型" width="80">
          <template #default="{ row }">
            <el-tag :type="row.type === 1 ? 'success' : 'danger'" size="small">
              {{ row.type === 1 ? '收入' : '支出' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column prop="amount" label="金额" width="130" align="right" sortable="custom">
          <template #default="{ row }">
            <span :class="row.type === 1 ? 'income' : 'expense'">
              {{ row.type === 1 ? '+' : '-' }}{{ formatMoney(row.amount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="交易明细" min-width="200">
          <template #default="{ row }">
            <span v-if="row.tradeSide">
              {{ row.stockCode }} {{ row.tradeSide === 'BUY' ? '买入' : '卖出' }}
              {{ row.quantity }} 股 @ {{ store.amountHidden ? '****' : row.tradePrice }}
              <span class="fee">费用 {{ formatMoney(feeOf(row)) }}</span>
            </span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'fin:record:add'" link type="primary" @click="openCopy(row)">复制</el-button>
            <el-button v-permission="'fin:record:edit'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-permission="'fin:record:delete'" link type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #append>
          <div v-if="rows.length" class="table-summary">
            <span class="muted">本页 {{ rows.length }} 条</span>
            <span>本页收入 <b class="income">+{{ formatMoney(pageIncome) }}</b></span>
            <span>本页支出 <b class="expense">-{{ formatMoney(pageExpense) }}</b></span>
            <span>本页结余 <b :class="pageBalance >= 0 ? 'income' : 'expense'">{{ formatMoney(pageBalance) }}</b></span>
          </div>
        </template>
      </el-table>
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        class="pager"
        @current-change="loadRecords"
        @size-change="onSizeChange"
      />
    </el-card>

    <!-- 新增/编辑 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑记录' : '新增记录'" width="620px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="记录模式">
          <el-radio-group v-model="form.mode">
            <el-radio-button label="normal">普通收支</el-radio-button>
            <el-radio-button label="trade">证券交易</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <template v-if="form.mode === 'trade'">
          <el-form-item label="股票代码">
            <el-input v-model="form.stockCode" placeholder="如 600519" clearable />
          </el-form-item>
          <el-form-item label="买卖方向">
            <el-radio-group v-model="form.tradeSide" @change="onTradeSideChange">
              <el-radio label="BUY">买入</el-radio>
              <el-radio label="SELL">卖出</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="成交数量">
            <el-input-number v-model="form.quantity" :min="1" :step="100" style="width: 180px" />
            <span class="unit">股</span>
          </el-form-item>
          <el-form-item label="成交价">
            <el-input-number v-model="form.tradePrice" :min="0" :precision="3" :step="0.01" style="width: 180px" />
            <span class="unit">元</span>
          </el-form-item>
          <el-form-item label="佣金">
            <el-input-number v-model="form.commission" :min="0" :precision="2" :step="1" style="width: 180px" />
          </el-form-item>
          <el-form-item label="印花税">
            <el-input-number
              v-model="form.stampDuty"
              :min="0"
              :precision="2"
              :step="1"
              :disabled="form.tradeSide === 'BUY'"
              style="width: 180px"
            />
            <span v-if="form.tradeSide === 'BUY'" class="unit muted">买入不收印花税</span>
          </el-form-item>
          <el-form-item label="过户费">
            <el-input-number v-model="form.transferFee" :min="0" :precision="2" :step="0.5" style="width: 180px" />
          </el-form-item>
          <el-form-item label="记账金额">
            <span class="amount-preview">{{ previewAmount }}</span>
            <span class="unit muted">成交额{{ form.tradeSide === 'BUY' ? '加' : '减' }}费用，由系统计算</span>
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="收支类型" prop="type">
            <el-radio-group v-model="form.type" @change="onTypeChange">
              <el-radio :label="1">收入</el-radio>
              <el-radio :label="2">支出</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="金额" prop="amount">
            <el-input-number v-model="form.amount" :min="0.01" :precision="2" :step="10" style="width: 180px" />
            <span class="unit">元</span>
          </el-form-item>
        </template>

        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 220px">
            <el-option v-for="item in formCategories" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="记账日期" prop="recordDate">
          <el-date-picker v-model="form.recordDate" type="date" value-format="YYYY-MM-DD" style="width: 220px" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
          <div class="common-remarks">
            <span class="common-remarks-label">常用备注：</span>
            <el-tag
              v-for="item in currentCommonRemarks"
              :key="item.text"
              class="remark-tag"
              effect="plain"
              :closable="item.custom"
              @click="form.remark = item.text"
              @close="removeCustomRemark(item.text)"
            >
              {{ item.text }}
            </el-tag>
            <el-button link type="primary" size="small" @click="addCustomRemark">＋ 添加常用</el-button>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 批量记账 -->
    <el-dialog v-model="batchVisible" title="批量记账" width="900px" :close-on-click-modal="false">
      <div class="batch-toolbar">
        <span class="muted">逐行填写，保存时按行依次新增，仅支持普通收支</span>
        <div>
          <el-date-picker
            v-model="batchDefaultDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="统一日期"
            size="small"
            style="width: 150px"
          />
          <el-button size="small" @click="applyBatchDate">应用到全部</el-button>
          <el-button size="small" type="primary" plain @click="addBatchRow">添加一行</el-button>
        </div>
      </div>
      <el-table :data="batchRows" border size="small" row-key="key" max-height="420">
        <el-table-column label="#" type="index" width="46" />
        <el-table-column label="类型" width="96">
          <template #default="{ row }">
            <el-select v-model="row.type" size="small" @change="onBatchTypeChange(row)">
              <el-option label="收入" :value="1" />
              <el-option label="支出" :value="2" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130">
          <template #default="{ row }">
            <el-input-number
              v-model="row.amount"
              :min="0.01"
              :precision="2"
              :step="10"
              :controls="false"
              size="small"
              style="width: 110px"
            />
          </template>
        </el-table-column>
        <el-table-column label="分类" width="150">
          <template #default="{ row }">
            <el-select v-model="row.categoryId" size="small" placeholder="请选择" style="width: 130px">
              <el-option
                v-for="item in batchCategoriesOf(row)"
                :key="item.id"
                :label="item.name"
                :value="item.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="日期" width="150">
          <template #default="{ row }">
            <el-date-picker
              v-model="row.recordDate"
              type="date"
              value-format="YYYY-MM-DD"
              size="small"
              style="width: 135px"
            />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="150">
          <template #default="{ row }">
            <el-input v-model="row.remark" size="small" maxlength="255" placeholder="选填" />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'ok'" type="success" size="small">成功</el-tag>
            <el-tag v-else-if="row.status === 'fail'" type="danger" size="small">失败</el-tag>
            <span v-else class="muted">待保存</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ $index }">
            <el-button link type="primary" @click="copyBatchRow($index)">复制</el-button>
            <el-button link type="danger" :disabled="batchRows.length === 1" @click="removeBatchRow($index)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <span class="batch-summary muted">{{ batchSummary }}</span>
        <el-button :disabled="batchSubmitting" @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchSubmitting" @click="onBatchSubmit">
          保存 {{ batchRows.length }} 条
        </el-button>
      </template>
    </el-dialog>

    <!-- CSV 导入 -->
    <el-dialog v-model="importVisible" title="导入收支记录" width="880px" :close-on-click-modal="false">
      <div class="import-toolbar">
        <div>
          <input
            ref="importFileRef"
            type="file"
            accept=".csv,text/csv"
            class="import-file"
            @change="onImportFileChange"
          />
          <el-button size="small" type="primary" plain @click="pickImportFile">选择 CSV 文件</el-button>
          <el-button size="small" @click="downloadTemplate">下载模板</el-button>
          <el-button v-if="importRows.length" size="small" :disabled="importing" @click="resetImport">
            重新选择
          </el-button>
        </div>
        <span class="muted">列顺序：日期, 类型, 分类, 金额, 备注（UTF-8 编码）</span>
      </div>

      <el-table v-if="importRows.length" v-loading="importing" :data="importRows" border size="small" max-height="360">
        <el-table-column label="行号" width="66">
          <template #default="{ row }">{{ row.line }}</template>
        </el-table-column>
        <el-table-column prop="recordDate" label="日期" width="110" />
        <el-table-column label="类型" width="76">
          <template #default="{ row }">
            <el-tag v-if="row.type === 1" type="success" size="small">收入</el-tag>
            <el-tag v-else-if="row.type === 2" type="danger" size="small">支出</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">
            {{ row.amount === null || row.amount === undefined ? '—' : formatNumber(row.amount) }}
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="130" show-overflow-tooltip />
        <el-table-column label="校验 / 状态" min-width="170">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'ok'" type="success" size="small">已导入</el-tag>
            <el-tag v-else-if="row.status === 'fail'" type="danger" size="small">导入失败</el-tag>
            <span v-else-if="row.error" class="import-error">{{ row.error }}</span>
            <el-tag v-else type="info" size="small">可导入</el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="请选择要导入的 CSV 文件" :image-size="60" />

      <div v-if="importRows.length" class="import-summary">
        <span>
          共 {{ importRows.length }} 行，可导入 {{ importValidCount }} 行，异常
          {{ importRows.length - importValidCount }} 行
        </span>
        <el-progress v-if="importing" :percentage="importProgress" :stroke-width="6" style="width: 200px" />
      </div>

      <template #footer>
        <el-button :disabled="importing" @click="importVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="importing"
          :disabled="!importValidCount"
          @click="onImportSubmit"
        >
          导入 {{ importValidCount }} 条
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/store/user'
import {
  batchDeleteRecords,
  createRecord,
  deleteRecord,
  exportRecords,
  listCategories,
  monthlyTrend,
  pageRecords,
  statRecords,
  updateRecord
} from '@/api/finance'

const store = useUserStore()
const loading = ref(false)
const saving = ref(false)
const exporting = ref(false)
const dialogVisible = ref(false)
const formRef = ref(null)
const tableRef = ref(null)
const rows = ref([])
const total = ref(0)
const categories = ref([])
const selectedIds = ref([])
const stat = reactive({ totalIncome: 0, totalExpense: 0, balance: 0 })
const monthStat = reactive({ income: 0, expense: 0, prevIncome: 0, prevExpense: 0 })
const monthTitle = ref('')

const FILTER_KEY = 'stock_record_filters'
const savedFilters = loadSavedFilters()
const activeQuick = ref(savedFilters?.activeQuick || '')

const filters = reactive({
  type: savedFilters?.type ?? null,
  categoryId: savedFilters?.categoryId ?? null,
  dateRange: savedFilters?.dateRange || [],
  keyword: savedFilters?.keyword || '',
  page: 1,
  size: savedFilters?.size || 10,
  sortBy: savedFilters?.sortBy || '',
  sortOrder: savedFilters?.sortOrder || ''
})

// 读取上次筛选条件，字段做类型校验，异常时回退默认值
function loadSavedFilters() {
  try {
    const raw = JSON.parse(localStorage.getItem(FILTER_KEY) || 'null')
    if (!raw || typeof raw !== 'object') return null
    return {
      type: raw.type === 1 || raw.type === 2 ? raw.type : null,
      categoryId: typeof raw.categoryId === 'number' ? raw.categoryId : null,
      dateRange: Array.isArray(raw.dateRange) && raw.dateRange.length === 2 ? raw.dateRange : [],
      keyword: typeof raw.keyword === 'string' ? raw.keyword : '',
      size: [10, 20, 50].includes(raw.size) ? raw.size : 10,
      sortBy: typeof raw.sortBy === 'string' ? raw.sortBy : '',
      sortOrder: raw.sortOrder === 'asc' || raw.sortOrder === 'desc' ? raw.sortOrder : '',
      activeQuick: typeof raw.activeQuick === 'string' ? raw.activeQuick : ''
    }
  } catch (e) {
    return null
  }
}

function saveFilters() {
  try {
    localStorage.setItem(
      FILTER_KEY,
      JSON.stringify({
        type: filters.type,
        categoryId: filters.categoryId,
        dateRange: filters.dateRange,
        keyword: filters.keyword,
        size: filters.size,
        sortBy: filters.sortBy,
        sortOrder: filters.sortOrder,
        activeQuick: activeQuick.value
      })
    )
  } catch (e) {
    // 存储失败不影响正常查询
  }
}

const form = reactive(newForm())

function newForm() {
  return {
    id: null,
    mode: 'normal',
    type: 2,
    amount: null,
    categoryId: null,
    recordDate: today(),
    remark: '',
    stockCode: '',
    tradeSide: 'BUY',
    quantity: 100,
    tradePrice: null,
    commission: 5,
    stampDuty: 0,
    transferFee: 0
  }
}

function today() {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function fmtDate(d) {
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

// 快捷日期：本月 / 上月 / 近 7 天 / 本年，设置后立即查询
function setQuickRange(type) {
  const now = new Date()
  let start
  let end
  if (type === 'month') {
    start = new Date(now.getFullYear(), now.getMonth(), 1)
    end = now
  } else if (type === 'lastMonth') {
    start = new Date(now.getFullYear(), now.getMonth() - 1, 1)
    end = new Date(now.getFullYear(), now.getMonth(), 0)
  } else if (type === 'year') {
    start = new Date(now.getFullYear(), 0, 1)
    end = now
  } else {
    start = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 6)
    end = now
  }
  activeQuick.value = type
  filters.dateRange = [fmtDate(start), fmtDate(end)]
  filters.page = 1
  saveFilters()
  loadRecords()
  loadStat()
}

const rules = {
  type: [{ required: true, message: '请选择收支类型', trigger: 'change' }],
  amount: [{ required: true, message: '请输入金额', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  recordDate: [{ required: true, message: '请选择日期', trigger: 'change' }]
}

const commonRemarks = {
  1: ['工资', '奖金', '兼职收入', '投资收益', '利息收入', '退款', '报销'],
  2: ['餐饮', '交通出行', '购物', '住房缴费', '医疗健康', '教育培训', '休闲娱乐']
}

const CUSTOM_REMARKS_KEY = 'stock_record_custom_remarks'
const customRemarks = ref(loadCustomRemarks())

function loadCustomRemarks() {
  try {
    const raw = JSON.parse(localStorage.getItem(CUSTOM_REMARKS_KEY) || '{}')
    return {
      1: Array.isArray(raw[1]) ? raw[1].filter((r) => typeof r === 'string' && r.trim()) : [],
      2: Array.isArray(raw[2]) ? raw[2].filter((r) => typeof r === 'string' && r.trim()) : []
    }
  } catch (e) {
    return { 1: [], 2: [] }
  }
}

function saveCustomRemarks() {
  try {
    localStorage.setItem(CUSTOM_REMARKS_KEY, JSON.stringify(customRemarks.value))
  } catch (e) {
    ElMessage.error('常用备注保存失败，请检查浏览器存储权限')
  }
}

function addCustomRemark() {
  const text = (form.remark || '').trim()
  if (!text) {
    ElMessage.warning('请先在备注中输入要保存的内容')
    return
  }
  if (text.length > 20) {
    ElMessage.warning('常用备注不超过 20 个字')
    return
  }
  const type = effectiveType.value
  const exists = currentCommonRemarks.value.some((item) => item.text === text)
  if (exists) {
    ElMessage.warning('该备注已在常用列表中')
    return
  }
  customRemarks.value[type] = [...customRemarks.value[type], text]
  saveCustomRemarks()
  ElMessage.success('已添加到常用备注')
}

function removeCustomRemark(text) {
  const type = effectiveType.value
  customRemarks.value[type] = customRemarks.value[type].filter((r) => r !== text)
  saveCustomRemarks()
}

// 交易模式下收支类型由买卖方向决定
const effectiveType = computed(() => {
  if (form.mode === 'trade') {
    return form.tradeSide === 'BUY' ? 2 : 1
  }
  return form.type
})

const filterCategories = computed(() =>
  filters.type ? categories.value.filter((c) => c.type === filters.type) : categories.value
)

const formCategories = computed(() => categories.value.filter((c) => c.type === effectiveType.value))
const currentCommonRemarks = computed(() => {
  const type = effectiveType.value
  const builtin = (commonRemarks[type] || []).map((text) => ({ text, custom: false }))
  const custom = (customRemarks.value[type] || [])
    .filter((text) => !(commonRemarks[type] || []).includes(text))
    .map((text) => ({ text, custom: true }))
  return [...builtin, ...custom]
})

const previewAmount = computed(() => {
  const turnover = Number(form.tradePrice || 0) * Number(form.quantity || 0)
  const fees = Number(form.commission || 0) + Number(form.stampDuty || 0) + Number(form.transferFee || 0)
  const value = form.tradeSide === 'BUY' ? turnover + fees : turnover - fees
  return formatNumber(value)
})

function formatMoney(value) {
  if (store.amountHidden) return '****'
  return formatNumber(value)
}

function formatNumber(value) {
  const num = Number(value || 0)
  return num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const monthBalance = computed(() => Number(monthStat.income) - Number(monthStat.expense))
const monthPrevBalance = computed(() => Number(monthStat.prevIncome) - Number(monthStat.prevExpense))

// 当前页合计（与顶部按筛选条件全量统计的卡片互补）
const pageIncome = computed(() =>
  rows.value.filter((r) => r.type === 1).reduce((sum, r) => sum + Number(r.amount || 0), 0)
)
const pageExpense = computed(() =>
  rows.value.filter((r) => r.type === 2).reduce((sum, r) => sum + Number(r.amount || 0), 0)
)
const pageBalance = computed(() => pageIncome.value - pageExpense.value)

/**
 * 计算环比变化。gainWhenUp：true 表示数值上升是好事（收入、结余），false 表示上升是坏事（支出）。
 */
function diffOf(current, previous, gainWhenUp) {
  const cur = Number(current || 0)
  const prev = Number(previous || 0)
  if (prev === 0) {
    return cur === 0
      ? { text: '持平', cls: 'flat' }
      : { text: cur > 0 ? '新增' : '减少', cls: (cur > 0) === gainWhenUp ? 'good' : 'bad' }
  }
  const rate = ((cur - prev) / Math.abs(prev)) * 100
  if (Math.abs(rate) < 0.005) {
    return { text: '持平', cls: 'flat' }
  }
  const up = rate > 0
  const sign = up ? '+' : ''
  return {
    text: `${sign}${rate.toFixed(1)}%`,
    cls: up === gainWhenUp ? 'good' : 'bad'
  }
}

async function loadMonthStat() {
  const points = await monthlyTrend(2)
  const list = Array.isArray(points) ? points : []
  const current = list[list.length - 1] || {}
  const previous = list[list.length - 2] || {}
  monthStat.income = Number(current.income || 0)
  monthStat.expense = Number(current.expense || 0)
  monthStat.prevIncome = Number(previous.income || 0)
  monthStat.prevExpense = Number(previous.expense || 0)
  monthTitle.value = current.label || ''
}

function feeOf(row) {
  return Number(row.commission || 0) + Number(row.stampDuty || 0) + Number(row.transferFee || 0)
}

function buildQuery() {
  const [startDate, endDate] = filters.dateRange || []
  return {
    type: filters.type || undefined,
    categoryId: filters.categoryId || undefined,
    startDate: startDate || undefined,
    endDate: endDate || undefined,
    keyword: filters.keyword || undefined,
    page: filters.page,
    size: filters.size,
    sortBy: filters.sortBy || undefined,
    sortOrder: filters.sortOrder || undefined
  }
}

async function loadCategories() {
  categories.value = await listCategories()
}

async function loadRecords() {
  loading.value = true
  try {
    const data = await pageRecords(buildQuery())
    rows.value = data.items || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

async function loadStat() {
  const data = await statRecords(buildQuery())
  Object.assign(stat, data)
}

function onSearch() {
  clearTimeout(keywordTimer)
  filters.page = 1
  saveFilters()
  loadRecords()
  loadStat()
}

// 关键字输入防抖 400ms 自动查询，避免每敲一个字就请求
let keywordTimer = null
function onKeywordInput() {
  clearTimeout(keywordTimer)
  keywordTimer = setTimeout(() => {
    onSearch()
  }, 400)
}

onBeforeUnmount(() => {
  clearTimeout(keywordTimer)
})

function onReset() {
  filters.type = null
  filters.categoryId = null
  filters.dateRange = []
  filters.keyword = ''
  filters.page = 1
  activeQuick.value = ''
  try {
    localStorage.removeItem(FILTER_KEY)
  } catch (e) {
    // 忽略存储异常
  }
  loadRecords()
  loadStat()
}

function onSizeChange() {
  filters.page = 1
  saveFilters()
  loadRecords()
}

// 表头排序：日期/金额，交由后端排序后重新查询
function onSortChange({ prop, order }) {
  if (!order) {
    filters.sortBy = ''
    filters.sortOrder = ''
  } else {
    filters.sortBy = prop
    filters.sortOrder = order === 'ascending' ? 'asc' : 'desc'
  }
  filters.page = 1
  saveFilters()
  loadRecords()
}

function onTypeChange() {
  // 类型切换后原分类可能不匹配，清空重选
  if (!formCategories.value.some((c) => c.id === form.categoryId)) {
    form.categoryId = null
  }
}

function onTradeSideChange() {
  if (form.tradeSide === 'BUY') {
    form.stampDuty = 0
  }
  if (!formCategories.value.some((c) => c.id === form.categoryId)) {
    form.categoryId = null
  }
}

function resetForm(row) {
  Object.assign(form, newForm())
  if (row) {
    form.id = row.id
    form.recordDate = row.recordDate
    form.remark = row.remark || ''
    form.categoryId = row.categoryId
    if (row.tradeSide) {
      form.mode = 'trade'
      form.stockCode = row.stockCode
      form.tradeSide = row.tradeSide
      form.quantity = row.quantity
      form.tradePrice = row.tradePrice
      form.commission = Number(row.commission || 0)
      form.stampDuty = Number(row.stampDuty || 0)
      form.transferFee = Number(row.transferFee || 0)
    } else {
      form.mode = 'normal'
      form.type = row.type
      form.amount = Number(row.amount)
    }
  }
}

function openCreate() {
  resetForm(null)
  dialogVisible.value = true
}

function openEdit(row) {
  resetForm(row)
  dialogVisible.value = true
}

// 复制新增：预填原记录内容，但清空 id，保存时走新增
function openCopy(row) {
  resetForm(row)
  form.id = null
  dialogVisible.value = true
}

async function onSubmit() {
  if (saving.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const base = {
    categoryId: form.categoryId,
    recordDate: form.recordDate,
    remark: form.remark || null
  }
  let payload
  if (form.mode === 'trade') {
    payload = {
      ...base,
      stockCode: form.stockCode || null,
      tradeSide: form.tradeSide,
      quantity: form.quantity,
      tradePrice: form.tradePrice,
      commission: form.commission || 0,
      stampDuty: form.tradeSide === 'SELL' ? form.stampDuty || 0 : 0,
      transferFee: form.transferFee || 0
    }
  } else {
    payload = { ...base, type: form.type, amount: form.amount }
  }

  saving.value = true
  try {
    if (form.id) {
      await updateRecord(form.id, payload)
      ElMessage.success('已保存')
    } else {
      await createRecord(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
  } finally {
    saving.value = false
  }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除 ${row.recordDate} 的这条记录吗？`, '确认删除', { type: 'warning' })
  } catch (e) {
    return
  }
  await deleteRecord(row.id)
  ElMessage.success('已删除')
  await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
}

function onSelectionChange(selection) {
  selectedIds.value = selection.map((row) => row.id)
}

async function onBatchDelete() {
  if (!selectedIds.value.length) return
  try {
    await ElMessageBox.confirm(
      `确定删除选中的 ${selectedIds.value.length} 条记录吗？`,
      '批量删除',
      { type: 'warning' }
    )
  } catch (e) {
    return
  }
  await batchDeleteRecords(selectedIds.value)
  ElMessage.success('已删除')
  tableRef.value?.clearSelection()
  await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
}

// ---------- 批量记账 ----------
const batchVisible = ref(false)
const batchSubmitting = ref(false)
const batchDefaultDate = ref(today())
const batchRows = ref([])
let batchKey = 0

function newBatchRow() {
  return {
    key: ++batchKey,
    type: 2,
    amount: null,
    categoryId: null,
    recordDate: today(),
    remark: '',
    status: ''
  }
}

function openBatch() {
  if (!batchRows.value.length) {
    batchRows.value = [newBatchRow(), newBatchRow()]
  }
  batchDefaultDate.value = today()
  batchVisible.value = true
}

function addBatchRow() {
  batchRows.value.push(newBatchRow())
}

function removeBatchRow(index) {
  if (batchRows.value.length > 1) {
    batchRows.value.splice(index, 1)
  }
}

// 复制指定行到其下方，状态重置为待保存
function copyBatchRow(index) {
  const source = batchRows.value[index]
  if (!source) return
  batchRows.value.splice(index + 1, 0, { ...source, key: ++batchKey, status: '' })
}

function batchCategoriesOf(row) {
  return categories.value.filter((c) => c.type === row.type)
}

function onBatchTypeChange(row) {
  if (!batchCategoriesOf(row).some((c) => c.id === row.categoryId)) {
    row.categoryId = null
  }
}

function applyBatchDate() {
  if (!batchDefaultDate.value) {
    ElMessage.warning('请先选择统一日期')
    return
  }
  batchRows.value.forEach((row) => {
    row.recordDate = batchDefaultDate.value
  })
}

const batchSummary = computed(() => {
  const total = batchRows.value.length
  const ok = batchRows.value.filter((row) => row.status === 'ok').length
  const fail = batchRows.value.filter((row) => row.status === 'fail').length
  return `共 ${total} 行 · 成功 ${ok} · 失败 ${fail}`
})

function validateBatchRow(row, index) {
  const no = index + 1
  if (row.type !== 1 && row.type !== 2) return `第 ${no} 行：请选择类型`
  const amount = Number(row.amount)
  if (!Number.isFinite(amount) || amount <= 0) return `第 ${no} 行：请输入大于 0 的金额`
  if (!row.categoryId) return `第 ${no} 行：请选择分类`
  if (!row.recordDate) return `第 ${no} 行：请选择日期`
  return ''
}

async function onBatchSubmit() {
  if (batchSubmitting.value) return
  const pendingRows = batchRows.value.filter((row) => row.status !== 'ok')
  if (!pendingRows.length) {
    ElMessage.warning('没有待保存的行')
    return
  }
  for (let i = 0; i < batchRows.value.length; i += 1) {
    const row = batchRows.value[i]
    if (row.status === 'ok') continue
    const error = validateBatchRow(row, i)
    if (error) {
      ElMessage.warning(error)
      return
    }
  }

  batchSubmitting.value = true
  let okCount = 0
  let failCount = 0
  try {
    for (const row of batchRows.value) {
      if (row.status === 'ok') continue
      try {
        await createRecord({
          type: row.type,
          amount: Number(row.amount),
          categoryId: row.categoryId,
          recordDate: row.recordDate,
          remark: row.remark || null
        })
        row.status = 'ok'
        okCount += 1
      } catch (e) {
        row.status = 'fail'
        failCount += 1
      }
    }
    if (okCount) {
      await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
    }
    if (failCount) {
      ElMessage.warning(`已保存 ${okCount} 条，${failCount} 条失败，可修正后重试`)
    } else {
      ElMessage.success(`已批量保存 ${okCount} 条`)
      batchRows.value = [newBatchRow(), newBatchRow()]
      batchVisible.value = false
    }
  } finally {
    batchSubmitting.value = false
  }
}

// ---------- CSV 导入 ----------
const importVisible = ref(false)
const importing = ref(false)
const importProgress = ref(0)
const importRows = ref([])
const importFileRef = ref(null)

function openImport() {
  resetImport()
  importVisible.value = true
}

function pickImportFile() {
  importFileRef.value?.click()
}

function resetImport() {
  importRows.value = []
  importProgress.value = 0
  if (importFileRef.value) {
    importFileRef.value.value = ''
  }
}

function downloadTemplate() {
  const content = '\ufeff日期,类型,分类,金额,备注\n'
  const blob = new Blob([content], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = '收支导入模板.csv'
  link.click()
  URL.revokeObjectURL(url)
}

// 简易 CSV 解析：支持双引号包裹、字段内逗号与换行
function parseCsv(text) {
  const rows = []
  let row = []
  let field = ''
  let inQuotes = false
  for (let i = 0; i < text.length; i += 1) {
    const ch = text[i]
    if (inQuotes) {
      if (ch === '"') {
        if (text[i + 1] === '"') {
          field += '"'
          i += 1
        } else {
          inQuotes = false
        }
      } else {
        field += ch
      }
      continue
    }
    if (ch === '"') {
      inQuotes = true
    } else if (ch === ',') {
      row.push(field)
      field = ''
    } else if (ch === '\n') {
      row.push(field)
      rows.push(row)
      row = []
      field = ''
    } else if (ch !== '\r') {
      field += ch
    }
  }
  if (field !== '' || row.length) {
    row.push(field)
    rows.push(row)
  }
  return rows.filter((cells) => cells.some((cell) => String(cell).trim() !== ''))
}

function normalizeImportDate(raw) {
  const text = String(raw || '')
    .trim()
    .replace(/[/.]/g, '-')
  const matched = text.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/)
  if (!matched) return ''
  const year = Number(matched[1])
  const month = Number(matched[2])
  const day = Number(matched[3])
  const date = new Date(year, month - 1, day)
  if (date.getFullYear() !== year || date.getMonth() !== month - 1 || date.getDate() !== day) {
    return ''
  }
  return `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`
}

function normalizeImportType(raw) {
  const text = String(raw || '').trim()
  if (text === '收入' || text === '1') return 1
  if (text === '支出' || text === '2') return 2
  return 0
}

function buildImportRow(cells, line) {
  const values = cells.map((cell) => String(cell ?? '').trim())
  const recordDate = normalizeImportDate(values[0])
  const type = normalizeImportType(values[1])
  const categoryName = values[2]
  const amount = Number(values[3])
  const remark = values[4] || ''
  const category = categories.value.find((item) => item.type === type && item.name === categoryName)
  const errors = []
  if (!recordDate) errors.push('日期格式应为 YYYY-MM-DD')
  if (!type) errors.push('类型仅支持 收入/支出')
  if (!categoryName) errors.push('分类不能为空')
  else if (type && !category) errors.push(`分类「${categoryName}」不存在`)
  if (!Number.isFinite(amount) || amount <= 0) errors.push('金额需大于 0')
  else if (amount > 999999999.99) errors.push('金额超出范围')
  return {
    line,
    recordDate: recordDate || values[0],
    type,
    categoryId: category ? category.id : null,
    categoryName,
    amount: Number.isFinite(amount) && amount > 0 ? Number(amount.toFixed(2)) : null,
    remark,
    error: errors.join('；'),
    status: ''
  }
}

async function onImportFileChange(event) {
  const file = event.target.files && event.target.files[0]
  if (!file) return
  if (!/\.csv$/i.test(file.name)) {
    ElMessage.warning('请选择 .csv 文件')
    resetImport()
    return
  }
  let text = ''
  try {
    text = await file.text()
  } catch (e) {
    ElMessage.error('文件读取失败，请重试')
    resetImport()
    return
  }
  const matrix = parseCsv(text.replace(/^\ufeff/, ''))
  if (!matrix.length) {
    ElMessage.warning('文件内容为空')
    resetImport()
    return
  }
  const firstRow = matrix[0].map((cell) => String(cell).trim())
  const hasHeader = firstRow.some((cell) => cell.includes('日期'))
  const dataRows = hasHeader ? matrix.slice(1) : matrix
  if (!dataRows.length) {
    ElMessage.warning('未找到可导入的数据行')
    resetImport()
    return
  }
  const offset = hasHeader ? 2 : 1
  importRows.value = dataRows.map((cells, index) => buildImportRow(cells, index + offset))
  const validCount = importRows.value.filter((row) => !row.error).length
  ElMessage.success(`解析完成，可导入 ${validCount} 行`)
}

const importValidCount = computed(
  () => importRows.value.filter((row) => !row.error && row.status !== 'ok').length
)

async function onImportSubmit() {
  if (importing.value) return
  const targets = importRows.value.filter((row) => !row.error && row.status !== 'ok')
  if (!targets.length) {
    ElMessage.warning('没有可导入的行')
    return
  }
  importing.value = true
  importProgress.value = 0
  let okCount = 0
  let failCount = 0
  try {
    for (let i = 0; i < targets.length; i += 1) {
      const row = targets[i]
      try {
        await createRecord({
          type: row.type,
          amount: row.amount,
          categoryId: row.categoryId,
          recordDate: row.recordDate,
          remark: row.remark || null
        })
        row.status = 'ok'
        okCount += 1
      } catch (e) {
        row.status = 'fail'
        failCount += 1
      }
      importProgress.value = Math.round(((i + 1) / targets.length) * 100)
    }
    if (okCount) {
      await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
    }
    if (failCount) {
      ElMessage.warning(`导入完成：成功 ${okCount} 条，失败 ${failCount} 条`)
    } else {
      ElMessage.success(`已导入 ${okCount} 条记录`)
      importVisible.value = false
    }
  } finally {
    importing.value = false
  }
}

async function onExport(onlySelected) {
  if (exporting.value) return
  exporting.value = true
  try {
    const query = buildQuery()
    delete query.page
    delete query.size
    const params = onlySelected ? { ids: selectedIds.value.join(',') } : query
    const blob = await exportRecords(params)
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `收支记录_${today()}.xlsx`
    link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } finally {
    exporting.value = false
  }
}

onMounted(async () => {
  await loadCategories()
  await Promise.all([loadRecords(), loadStat(), loadMonthStat()])
})
</script>

<style scoped>
.month-card {
  margin-bottom: 16px;
}

.month-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 12px;
}

.month-title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.month-tip {
  font-size: 12px;
}

.month-item {
  padding: 4px 0;
}

.month-diff {
  margin-top: 4px;
  font-size: 12px;
}

.month-diff.good {
  color: #16a34a;
}

.month-diff.bad {
  color: #dc2626;
}

.month-diff.flat {
  color: #909399;
}

.stat-row {
  margin-bottom: 16px;
}

.stat-label {
  font-size: 13px;
  color: #909399;
}

.stat-value {
  margin-top: 8px;
  font-size: 22px;
  font-weight: 600;
}

.income {
  color: #16a34a;
}

.expense {
  color: #dc2626;
}

.filter-card {
  margin-bottom: 16px;
}

.filter-card :deep(.el-form-item) {
  margin-bottom: 0;
}

.toolbar {
  margin-bottom: 12px;
}

.batch-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  font-size: 12px;
}

.batch-summary {
  margin-right: auto;
  font-size: 12px;
}

.import-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
  font-size: 12px;
}

.import-file {
  display: none;
}

.import-error {
  font-size: 12px;
  color: var(--el-color-danger);
}

.import-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
  font-size: 12px;
  color: var(--el-text-color-regular);
}

.pager {
  margin-top: 14px;
  justify-content: flex-end;
}

.table-summary {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 10px 16px;
  background: #f8fafc;
  border-top: 1px solid #e2e8f0;
  font-size: 13px;
  color: #606266;
}

.table-summary b {
  font-weight: 600;
}

.fee {
  margin-left: 6px;
  color: #909399;
  font-size: 12px;
}

.muted {
  color: #c0c4cc;
}

.unit {
  margin-left: 8px;
  font-size: 12px;
  color: #909399;
}

.common-remarks {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  width: 100%;
  margin-top: 8px;
}

.common-remarks-label {
  flex-shrink: 0;
  font-size: 12px;
  color: #909399;
}

.remark-tag {
  cursor: pointer;
}

.amount-preview {
  font-size: 16px;
  font-weight: 600;
  color: #409eff;
}
</style>
