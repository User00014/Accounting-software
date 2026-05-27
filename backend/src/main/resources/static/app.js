const API_BASE = '/api';

const state = {
    token: localStorage.getItem('bookkeeper_token') || '',
    user: null,
    availableAccounts: [],
    categories: [],
    accounts: [],
    entries: [],
    overview: null,
    entryType: 'EXPENSE',
    editEntryType: 'EXPENSE',
    editingEntryId: null,
    pendingRequests: 0,
    activeWorkspace: 'overview',
    entryPage: 1,
    pageSize: 40,
    selectionMode: '',
    selectionTarget: 'create',
    selectionSearch: '',
    dailyTrendZoom: 1,
    monthlyTrendZoom: 1,
    categoryPieZoom: 1
};

const subCategoryPresets = {
    '餐饮': ['早餐', '午餐', '晚餐', '饮料零食', '外卖', '聚餐'],
    '交通': ['公交地铁', '打车', '加油充电', '停车', '车票机票'],
    '购物': ['日用品', '服饰', '数码', '家居', '网购'],
    '居家': ['水电燃气', '物业', '维修', '家电', '清洁'],
    '娱乐': ['电影演出', '游戏', '会员订阅', '旅行'],
    '医疗': ['挂号', '药品', '检查', '保险'],
    '教育': ['课程', '书籍', '考试', '培训'],
    '工资': ['基本工资', '奖金', '补贴', '报销'],
    '投资': ['股息', '基金', '利息', '理财赎回'],
    default: ['日常', '临时', '固定', '其他']
};

const authView = document.getElementById('authView');
const appView = document.getElementById('appView');
const appProgress = document.getElementById('appProgress');
const progressBar = document.getElementById('progressBar');
const progressText = document.getElementById('progressText');
const messageBox = document.getElementById('message');
const loginForm = document.getElementById('loginForm');
const registerForm = document.getElementById('registerForm');
const loginAccountSelect = document.getElementById('loginAccountSelect');
const loginSubmitButton = document.getElementById('loginSubmitButton');
const loginHint = document.getElementById('loginHint');
const monthFilter = document.getElementById('monthFilter');
const periodFilter = document.getElementById('periodFilter');
const startDateFilter = document.getElementById('startDateFilter');
const endDateFilter = document.getElementById('endDateFilter');
const refreshOverviewButton = document.getElementById('refreshOverviewButton');
const customRangeControls = document.getElementById('customRangeControls');
const anchorDateLabel = document.getElementById('anchorDateLabel');
const periodLabel = document.getElementById('periodLabel');
const periodRangeLabel = document.getElementById('periodRangeLabel');
const summaryGrid = document.getElementById('summaryGrid');
const breakdownList = document.getElementById('breakdownList');
const dailyTrendChart = document.getElementById('dailyTrendChart');
const monthlyTrendChart = document.getElementById('monthlyTrendChart');
const categoryPieChart = document.getElementById('categoryPieChart');
const weekdayList = document.getElementById('weekdayList');
const insightList = document.getElementById('insightList');
const aiPromptInput = document.getElementById('aiPromptInput');
const aiApiKeyInput = document.getElementById('aiApiKeyInput');
const aiSummaryButton = document.getElementById('aiSummaryButton');
const aiSummaryResult = document.getElementById('aiSummaryResult');
const topExpenseList = document.getElementById('topExpenseList');
const entryForm = document.getElementById('entryForm');
const entryList = document.getElementById('entryList');
const entryPagination = document.getElementById('entryPagination');
const categorySelect = document.getElementById('categorySelect');
const accountSelect = document.getElementById('accountSelect');
const categoryPickerButton = document.getElementById('categoryPickerButton');
const accountPickerButton = document.getElementById('accountPickerButton');
const selectedCategoryText = document.getElementById('selectedCategoryText');
const selectedAccountText = document.getElementById('selectedAccountText');
const subCategorySelect = document.getElementById('subCategorySelect');
const formTitle = document.getElementById('formTitle');
const submitEntryButton = document.getElementById('submitEntryButton');
const editEntryModal = document.getElementById('editEntryModal');
const editEntryForm = document.getElementById('editEntryForm');
const editCategorySelect = document.getElementById('editCategorySelect');
const editAccountSelect = document.getElementById('editAccountSelect');
const editCategoryPickerButton = document.getElementById('editCategoryPickerButton');
const editAccountPickerButton = document.getElementById('editAccountPickerButton');
const editSelectedCategoryText = document.getElementById('editSelectedCategoryText');
const editSelectedAccountText = document.getElementById('editSelectedAccountText');
const closeEditEntryButton = document.getElementById('closeEditEntryButton');
const cancelEditEntryButton = document.getElementById('cancelEditEntryButton');
const userDisplayName = document.getElementById('userDisplayName');
const userAccountName = document.getElementById('userAccountName');
const userAvatar = document.getElementById('userAvatar');
const typeFilter = document.getElementById('typeFilter');
const entryStartDateFilter = document.getElementById('entryStartDateFilter');
const entryEndDateFilter = document.getElementById('entryEndDateFilter');
const categoryKeywordFilter = document.getElementById('categoryKeywordFilter');
const accountKeywordFilter = document.getElementById('accountKeywordFilter');
const categoryFilterOptions = document.getElementById('categoryFilterOptions');
const accountFilterOptions = document.getElementById('accountFilterOptions');
const noteKeywordFilter = document.getElementById('noteKeywordFilter');
const accountMiniList = document.getElementById('accountMiniList');
const quickMonthLabel = document.getElementById('quickMonthLabel');
const quickNetLabel = document.getElementById('quickNetLabel');
const accountMiniCount = document.getElementById('accountMiniCount');
const accountMiniTotal = document.getElementById('accountMiniTotal');
const workspaceBadge = document.getElementById('workspaceBadge');
const workspaceTitle = document.getElementById('workspaceTitle');
const workspaceSubtitle = document.getElementById('workspaceSubtitle');
const importForm = document.getElementById('importForm');
const csvFilesInput = document.getElementById('csvFiles');
const previewImportButton = document.getElementById('previewImportButton');
const importResult = document.getElementById('importResult');
const exportCsvButton = document.getElementById('exportCsvButton');
const mappingSelects = {
    date: document.getElementById('mapDate'),
    type: document.getElementById('mapType'),
    amount: document.getElementById('mapAmount'),
    receive: document.getElementById('mapReceive'),
    expend: document.getElementById('mapExpend'),
    category: document.getElementById('mapCategory'),
    account: document.getElementById('mapAccount'),
    note: document.getElementById('mapNote')
};
const selectionModal = document.getElementById('selectionModal');
const selectionTitle = document.getElementById('selectionTitle');
const selectionHint = document.getElementById('selectionHint');
const selectionTabs = document.getElementById('selectionTabs');
const selectionGrid = document.getElementById('selectionGrid');
const selectionCreateForm = document.getElementById('selectionCreateForm');
const selectionNameInput = document.getElementById('selectionNameInput');
const selectionExtraField = document.getElementById('selectionExtraField');
const selectionExtraInput = document.getElementById('selectionExtraInput');
const selectionCreateButton = document.getElementById('selectionCreateButton');
const closeSelectionButton = document.getElementById('closeSelectionButton');
const selectionSearchInput = document.getElementById('selectionSearchInput');
const selectionQuickSelect = document.getElementById('selectionQuickSelect');
const workspaceCopy = {
    overview: {
        badge: 'Monthly Intelligence',
        title: '用时间维度看清收支变化',
        subtitle: '收入、支出、结余、分类和账户分布集中在这里，默认打开最近有数据的周期。'
    },
    records: {
        badge: 'Ledger Records',
        title: '新增、筛选和核对每一笔流水',
        subtitle: '这里是日常录入和完整明细，支持周期、类型、分类、账户和备注的搜索。'
    },
    data: {
        badge: 'Data Import Export',
        title: '导入历史账本，导出标准 CSV',
        subtitle: '字段可自动识别，也可以手动映射；导入时会校验日期、金额并自动跳过重复流水。'
    }
};

document.querySelectorAll('.tab-button').forEach((button) => {
    button.addEventListener('click', () => switchTab(button.dataset.tab));
});

document.querySelectorAll('.type-button').forEach((button) => {
    if (button.dataset.type) {
        button.addEventListener('click', () => setEntryType(button.dataset.type));
    }
});

document.querySelectorAll('[data-edit-type]').forEach((button) => {
    button.addEventListener('click', () => setEditEntryType(button.dataset.editType));
});

document.querySelectorAll('.workspace-nav-button').forEach((button) => {
    button.addEventListener('click', () => switchWorkspace(button.dataset.workspace));
});

document.getElementById('searchButton').addEventListener('click', () => {
    withProgress('正在筛选账目...', () => loadEntries()).catch(showError);
});
document.getElementById('resetSearchButton').addEventListener('click', async () => {
    typeFilter.value = '';
    entryStartDateFilter.value = '';
    entryEndDateFilter.value = '';
    categoryKeywordFilter.value = '';
    accountKeywordFilter.value = '';
    noteKeywordFilter.value = '';
    await withProgress('正在重置筛选...', () => loadEntries());
});

document.getElementById('logoutButton').addEventListener('click', logout);
closeEditEntryButton.addEventListener('click', closeEditEntryModal);
cancelEditEntryButton.addEventListener('click', closeEditEntryModal);
editEntryModal.addEventListener('click', (event) => {
    if (event.target === editEntryModal) {
        closeEditEntryModal();
    }
});
periodFilter.addEventListener('change', () => {
    updatePeriodControls();
    showMessage('筛选条件已调整，点击“刷新数据”后应用到图表和明细。');
});
monthFilter.addEventListener('change', markPeriodDirty);
startDateFilter.addEventListener('change', markPeriodDirty);
endDateFilter.addEventListener('change', markPeriodDirty);
refreshOverviewButton.addEventListener('click', refreshCurrentPeriod);
previewImportButton.addEventListener('click', previewImportFields);
exportCsvButton.addEventListener('click', exportCsv);
aiApiKeyInput.value = localStorage.getItem('bookkeeper_deepseek_api_key') || '';
aiApiKeyInput.addEventListener('change', () => {
    const value = aiApiKeyInput.value.trim();
    if (value) {
        localStorage.setItem('bookkeeper_deepseek_api_key', value);
    } else {
        localStorage.removeItem('bookkeeper_deepseek_api_key');
    }
});
aiSummaryButton.addEventListener('click', generateAiSummary);
categoryPickerButton.addEventListener('click', () => openSelectionModal('category', 'create'));
accountPickerButton.addEventListener('click', () => openSelectionModal('account', 'create'));
editCategoryPickerButton.addEventListener('click', () => openSelectionModal('category', 'edit'));
editAccountPickerButton.addEventListener('click', () => openSelectionModal('account', 'edit'));
subCategorySelect.addEventListener('change', () => {
    if (subCategorySelect.value) {
        showMessage(`已选择二级分类：${subCategorySelect.value}。此项仅辅助录入，不写入账目结果。`);
    }
});
closeSelectionButton.addEventListener('click', closeSelectionModal);
selectionModal.addEventListener('click', (event) => {
    if (event.target === selectionModal) {
        closeSelectionModal();
    }
});
selectionCreateForm.addEventListener('submit', createSelectionItem);
selectionSearchInput.addEventListener('input', () => {
    state.selectionSearch = selectionSearchInput.value.trim();
    renderSelectionContent();
});
selectionQuickSelect.addEventListener('change', () => {
    if (!selectionQuickSelect.value) {
        return;
    }
    selectCurrentModalItem(selectionQuickSelect.value);
});

loginForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const body = Object.fromEntries(new FormData(loginForm).entries());
    const validationMessage = validateAccountName(body.accountName);
    if (validationMessage) {
        showMessage(validationMessage);
        return;
    }
    await handleAuth('/auth/login', body);
});

registerForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const body = Object.fromEntries(new FormData(registerForm).entries());
    const validationMessage = validateAccountName(body.accountName);
    if (validationMessage) {
        showMessage(validationMessage);
        return;
    }
    await handleAuth('/auth/register', body);
});

entryForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const formData = new FormData(entryForm);
    const payload = {
        type: state.entryType,
        amount: Number(formData.get('amount')).toFixed(2),
        categoryId: Number(formData.get('categoryId')),
        accountId: Number(formData.get('accountId')),
        transactionDate: formData.get('transactionDate'),
        note: formData.get('note')
    };

    try {
        await apiFetch('/entries', { method: 'POST', body: JSON.stringify(payload) });
        showMessage('账目已保存。');
        resetEntryForm();
        await Promise.all([loadOverview(), loadEntries(), loadAccounts()]);
    } catch (error) {
        showError(error);
    }
});

editEntryForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (!state.editingEntryId) {
        return;
    }
    const formData = new FormData(editEntryForm);
    const payload = {
        type: state.editEntryType,
        amount: Number(formData.get('amount')).toFixed(2),
        categoryId: Number(formData.get('categoryId')),
        accountId: Number(formData.get('accountId')),
        transactionDate: formData.get('transactionDate'),
        note: formData.get('note')
    };

    try {
        await apiFetch(`/entries/${state.editingEntryId}`, { method: 'PUT', body: JSON.stringify(payload) });
        closeEditEntryModal();
        showMessage('账目已更新。');
        await Promise.all([loadOverview(), loadEntries(), loadAccounts()]);
    } catch (error) {
        showError(error);
    }
});

importForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const files = Array.from(csvFilesInput.files || []);
    if (!files.length) {
        showMessage('请先选择至少一个 CSV 文件。');
        return;
    }

    const formData = new FormData();
    files.forEach((file) => formData.append('files', file));
    const mapping = collectMapping();
    if (Object.keys(mapping).length) {
        formData.append('mapping', JSON.stringify(mapping));
    }

    try {
        const result = await withProgress('正在导入 CSV，请稍等...', () => apiFetch('/import-export/import', {
            method: 'POST',
            body: formData
        }));
        renderImportResult(result);
        showMessage(`导入完成：新增 ${result.importedEntries} 笔账目，跳过 ${result.skippedDuplicates} 笔重复记录。`);
        await Promise.all([loadCategories(), loadAccounts()]);
        updateCategoryOptions();
        updateAccountOptions();
        await Promise.all([loadOverview(), loadEntries()]);
    } catch (error) {
        showError(error);
    }
});

init();

async function init() {
    populateMappingSelects([], {});
    monthFilter.value = getCurrentMonthValue();
    startDateFilter.value = today();
    endDateFilter.value = today();
    updatePeriodControls();
    entryForm.elements.transactionDate.value = today();
    if (!state.token) {
        await withProgress('正在读取账户列表...', () => loadAvailableAccounts());
        switchToAuth();
        return;
    }

    try {
        await withProgress('正在进入账本...', () => bootstrapApp());
    } catch (error) {
        logout(false);
        showError(error);
    }
}

async function bootstrapApp() {
    const user = await apiFetch('/auth/me');
    state.user = user;
    hydrateProfile();
    await Promise.all([loadCategories(), loadAccounts()]);
    updateCategoryOptions();
    updateAccountOptions();
    await loadLatestMonth();
    await Promise.all([loadOverview(), loadEntries()]);
    switchToApp();
}

async function handleAuth(path, body) {
    try {
        body.accountName = body.accountName.trim();
        const result = await apiFetch(path, {
            method: 'POST',
            body: JSON.stringify(body)
        }, false);

        state.token = result.token;
        localStorage.setItem('bookkeeper_token', result.token);
        clearForms();
        await loadAvailableAccounts();
        showMessage('已经进入你的个人账本。');
        await bootstrapApp();
    } catch (error) {
        showError(error);
    }
}

async function loadAvailableAccounts() {
    try {
        state.availableAccounts = await apiFetch('/auth/accounts', {}, false);
        renderLoginAccountOptions();
    } catch (error) {
        state.availableAccounts = [];
        renderLoginAccountOptions();
        showError(error);
    }
}

async function loadCategories() {
    state.categories = await apiFetch('/categories');
    renderFilterOptions();
    updateEditCategoryOptions();
}

async function loadAccounts() {
    state.accounts = await apiFetch('/accounts');
    updateAccountOptions();
    updateEditAccountOptions();
    renderFilterOptions();
}

function renderFilterOptions() {
    if (categoryFilterOptions) {
        const names = [...new Set(state.categories
            .filter(categorySelectable)
            .map(categoryDisplayName))]
            .sort();
        categoryFilterOptions.innerHTML = names.map((name) => `<option value="${escapeHtml(name)}"></option>`).join('');
    }
    if (accountFilterOptions) {
        accountFilterOptions.innerHTML = state.accounts
            .map((account) => `<option value="${escapeHtml(account.name)}"></option>`)
            .join('');
    }
}

async function loadLatestMonth() {
    const result = await apiFetch('/dashboard/latest-month');
    if (result.month) {
        monthFilter.value = result.month;
        startDateFilter.value = `${result.month}-01`;
        endDateFilter.value = `${result.month}-01`;
    }
}

async function loadOverview() {
    const params = buildPeriodParams();
    state.overview = await apiFetch(`/dashboard/overview?${params.toString()}`);
    renderPeriodInfo();
    renderSummary();
    renderDailyTrend();
    renderMonthlyTrend();
    renderWeekdayBreakdown();
    renderCategoryBreakdown();
    renderCategoryPieChart();
    renderInsights();
    renderTopExpenses();
    renderAccountMiniList();
    renderQuickNote();
}

async function loadEntries() {
    const params = buildPeriodParams();
    if (typeFilter.value) {
        params.set('type', typeFilter.value);
    }
    appendEntrySearchParams(params);
    state.entries = await apiFetch(`/entries?${params.toString()}`);
    state.entryPage = 1;
    renderEntries();
}

function markPeriodDirty() {
    showMessage('筛选条件已调整，点击“刷新数据”后应用到图表和明细。');
}

async function refreshCurrentPeriod() {
    await withProgress('正在按当前筛选刷新数据...', () => Promise.all([loadOverview(), loadEntries()]));
    showMessage('数据已按当前筛选刷新。');
}

function appendEntrySearchParams(params) {
    if (entryStartDateFilter.value) {
        params.set('startDate', entryStartDateFilter.value);
        params.set('period', entryEndDateFilter.value ? 'CUSTOM' : 'WEEK');
    }
    if (entryEndDateFilter.value) {
        params.set('endDate', entryEndDateFilter.value);
        params.set('period', 'CUSTOM');
    }
    if (categoryKeywordFilter.value.trim()) {
        params.set('categoryKeyword', categoryKeywordFilter.value.trim());
    }
    if (accountKeywordFilter.value.trim()) {
        params.set('accountKeyword', accountKeywordFilter.value.trim());
    }
    if (noteKeywordFilter.value.trim()) {
        params.set('noteKeyword', noteKeywordFilter.value.trim());
    }
}

function buildPeriodParams() {
    const params = new URLSearchParams();
    params.set('period', periodFilter.value || 'MONTH');
    params.set('month', monthFilter.value || getCurrentMonthValue());
    if (periodFilter.value === 'WEEK') {
        params.set('startDate', startDateFilter.value || today());
    }
    if (periodFilter.value === 'CUSTOM') {
        if (startDateFilter.value) {
            params.set('startDate', startDateFilter.value);
        }
        if (endDateFilter.value) {
            params.set('endDate', endDateFilter.value);
        }
    }
    return params;
}

function updatePeriodControls() {
    const period = periodFilter.value;
    customRangeControls.classList.toggle('hidden', period !== 'CUSTOM' && period !== 'WEEK');
    monthFilter.type = period === 'WEEK' || period === 'CUSTOM' ? 'month' : 'month';
    monthFilter.parentElement.classList.toggle('hidden', period === 'CUSTOM');
    startDateFilter.parentElement.classList.toggle('hidden', period !== 'WEEK' && period !== 'CUSTOM');
    endDateFilter.parentElement.classList.toggle('hidden', period !== 'CUSTOM');
    startDateFilter.previousElementSibling.textContent = period === 'WEEK' ? '周内任意一天' : '开始日期';
    anchorDateLabel.textContent = period === 'YEAR' ? '分析年份'
        : period === 'QUARTER' ? '所在季度'
            : period === 'WEEK' ? '所在月份'
                : '分析月份';
}

function renderPeriodInfo() {
    if (!state.overview) {
        return;
    }
    const labelMap = {
        WEEK: '按周分析',
        MONTH: '按月分析',
        QUARTER: '按季度分析',
        YEAR: '按年分析',
        CUSTOM: '自定义分析'
    };
    periodLabel.textContent = labelMap[state.overview.period] || '当前周期';
    periodRangeLabel.textContent = `${state.overview.periodLabel || ''}：${state.overview.startDate} 至 ${state.overview.endDate}`;
}

function currentPeriodName() {
    const map = {
        WEEK: '本周',
        MONTH: '本月',
        QUARTER: '本季度',
        YEAR: '本年',
        CUSTOM: '当前周期'
    };
    return map[state.overview?.period] || '当前周期';
}

function previousPeriodName() {
    const map = {
        WEEK: '上周',
        MONTH: '上月',
        QUARTER: '上季度',
        YEAR: '上年',
        CUSTOM: '上一周期'
    };
    return map[state.overview?.period] || '上一周期';
}

async function withProgress(text, task) {
    startProgress(text);
    try {
        return await task();
    } finally {
        finishProgress();
    }
}

function startProgress(text) {
    state.pendingRequests += 1;
    progressText.textContent = text || '正在加载...';
    appProgress.hidden = false;
    progressBar.style.width = state.pendingRequests > 1 ? '86%' : '42%';
    document.body.classList.add('is-loading');
}

function finishProgress() {
    state.pendingRequests = Math.max(0, state.pendingRequests - 1);
    if (state.pendingRequests > 0) {
        return;
    }
    progressBar.style.width = '100%';
    window.setTimeout(() => {
        if (state.pendingRequests === 0) {
            appProgress.hidden = true;
            progressBar.style.width = '0%';
            document.body.classList.remove('is-loading');
        }
    }, 260);
}

function hydrateProfile() {
    const accountName = state.user.accountName || state.user.displayName || '用户';
    userDisplayName.textContent = state.user.displayName || accountName;
    userAccountName.textContent = `@${accountName}`;
    userAvatar.textContent = accountName.slice(0, 1);
}

function renderSummary() {
    const summary = state.overview.summary;
    const dailyExtremes = resolveDailyExpenseExtremes();
    const periodName = currentPeriodName();
    const cards = [
        {
            label: `${periodName}收入`,
            value: formatCurrency(summary.income),
            note: `共记录 ${summary.entryCount} 笔`
        },
        {
            label: `${periodName}支出`,
            value: formatCurrency(summary.expense),
            note: `较${previousPeriodName()} ${formatSignedPercent(summary.expenseChangeRate)}`
        },
        {
            label: '最高支出日',
            value: dailyExpenseDayValue(dailyExtremes.maxExpenseDay),
            note: dailyExpenseDayNote(dailyExtremes.maxExpenseDay, '支出最多')
        },
        {
            label: '最低支出日',
            value: dailyExpenseDayValue(dailyExtremes.minExpenseDay),
            note: dailyExpenseDayNote(dailyExtremes.minExpenseDay, '支出最少')
        },
        {
            label: `${periodName}结余`,
            value: formatCurrency(summary.net),
            note: summary.net >= 0 ? `${periodName}保持正向结余` : `${periodName}已出现超支`
        },
        {
            label: '日均支出',
            value: formatCurrency(summary.avgDailyExpense),
            note: `活跃记账 ${summary.activeDays} 天`
        },
        {
            label: '储蓄率',
            value: `${formatPercent(summary.savingRate)}`,
            note: `总资产 ${formatCurrency(summary.totalAsset)}`
        }
    ];

    summaryGrid.innerHTML = cards.map((card) => `
        <article class="summary-card">
            <span>${card.label}</span>
            <strong>${card.value}</strong>
            <p>${card.note}</p>
        </article>
    `).join('');
}

function renderDailyTrend() {
    const list = state.overview.dailyTrend || [];
    if (!list.length) {
        dailyTrendChart.innerHTML = '<div class="empty-state">当前周期还没有可用于趋势分析的数据。</div>';
        return;
    }

    const width = 820;
    const height = 260;
    const padding = { top: 18, right: 18, bottom: 34, left: 34 };
    const chartWidth = width - padding.left - padding.right;
    const chartHeight = height - padding.top - padding.bottom;
    const maxValue = Math.max(1, ...list.flatMap((item) => [Number(item.income), Number(item.expense)]));
    const zoomedMaxValue = Math.max(1, maxValue / state.dailyTrendZoom);
    const yFor = (value) => Math.max(
        padding.top,
        padding.top + chartHeight - (Number(value) / zoomedMaxValue) * chartHeight
    );

    const points = list.map((item, index) => {
        const x = padding.left + (chartWidth * index) / Math.max(1, list.length - 1);
        return {
            item,
            x,
            incomeY: yFor(item.income),
            expenseY: yFor(item.expense)
        };
    });
    const incomePoints = points.map((point) => `${point.x},${point.incomeY}`).join(' ');
    const expensePoints = points.map((point) => `${point.x},${point.expenseY}`).join(' ');

    const gridLines = [0.25, 0.5, 0.75, 1].map((ratio) => {
        const y = padding.top + chartHeight - chartHeight * ratio;
        return `<line x1="${padding.left}" y1="${y}" x2="${width - padding.right}" y2="${y}" stroke="rgba(22,33,38,0.08)" stroke-dasharray="4 6"></line>`;
    }).join('');

    const labelStep = Math.max(1, Math.ceil(list.length / 8));
    const labels = points.filter((_, index) => index === 0 || index === points.length - 1 || index % labelStep === 0).map((point) => {
        return `<text x="${point.x}" y="${height - 10}" font-size="10" text-anchor="middle" fill="#64727b">${point.item.label}</text>`;
    }).join('');
    const dayHoverAreas = points.map((point, index) => {
        const left = index === 0 ? padding.left : (points[index - 1].x + point.x) / 2;
        const right = index === points.length - 1 ? width - padding.right : (point.x + points[index + 1].x) / 2;
        const tooltip = `${point.item.date}\n收入：${formatCurrency(point.item.income)}\n支出：${formatCurrency(point.item.expense)}`;
        return `<rect class="day-hover-area" x="${left}" y="${padding.top}" width="${Math.max(3, right - left)}" height="${chartHeight}"
                      data-tooltip="${escapeHtml(tooltip)}"></rect>`;
    }).join('');
    const markers = points.map((point) => `
        <circle class="chart-point income" cx="${point.x}" cy="${point.incomeY}" r="4"></circle>
        <circle class="chart-point expense" cx="${point.x}" cy="${point.expenseY}" r="4"></circle>
    `).join('');

    dailyTrendChart.innerHTML = `
        <svg viewBox="0 0 ${width} ${height}" role="img" aria-label="周期按日收支趋势图">
            ${gridLines}
            <polyline fill="none" stroke="#1f9d68" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" points="${incomePoints}"></polyline>
            <polyline fill="none" stroke="#d57544" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" points="${expensePoints}"></polyline>
            ${labels}
            ${markers}
            ${dayHoverAreas}
        </svg>
        <div class="chart-legend">
            <span><i class="legend-dot income"></i>收入</span>
            <span><i class="legend-dot expense"></i>支出</span>
        </div>
    `;
    bindChartTooltips(dailyTrendChart);
    bindChartWheelZoom(dailyTrendChart, 'daily');
}

function renderMonthlyTrend() {
    const list = state.overview.monthlyTrend || [];
    if (!list.length) {
        monthlyTrendChart.innerHTML = '<div class="empty-state">暂无月度趋势数据。</div>';
        return;
    }

    const maxValue = Math.max(
        1,
        ...list.flatMap((item) => [Math.abs(Number(item.income)), Math.abs(Number(item.expense)), Math.abs(Number(item.net))])
    );

    const zoom = state.monthlyTrendZoom;
    const frameHeight = Math.round(132 + zoom * 52);
    const maxBarHeight = Math.max(96, frameHeight - 12);
    const columnWidth = Math.round(54 + zoom * 34);
    const barWidth = Math.round(10 + zoom * 4);
    const barGap = Math.round(5 + zoom * 2);
    const zoomPercent = Math.round(zoom * 100);
    const zoomedMaxValue = Math.max(1, maxValue / zoom);
    const bars = list.map((item) => {
        const incomeHeight = Math.min(maxBarHeight, Math.max(8, (Math.abs(Number(item.income)) / zoomedMaxValue) * maxBarHeight));
        const expenseHeight = Math.min(maxBarHeight, Math.max(8, (Math.abs(Number(item.expense)) / zoomedMaxValue) * maxBarHeight));
        const netHeight = Math.min(maxBarHeight, Math.max(8, (Math.abs(Number(item.net)) / zoomedMaxValue) * maxBarHeight));
        const tooltip = `${item.month}\n收入：${formatCurrency(item.income)}\n支出：${formatCurrency(item.expense)}\n结余：${formatCurrency(item.net)}`;
        return `
            <div class="month-column" data-tooltip="${escapeHtml(tooltip)}">
                <div class="month-bars" style="height:${frameHeight}px;gap:${barGap}px;">
                    <div class="month-bar income" style="width:${barWidth}px;height:${incomeHeight}px;"></div>
                    <div class="month-bar expense" style="width:${barWidth}px;height:${expenseHeight}px;"></div>
                    <div class="month-bar net" style="width:${barWidth}px;height:${netHeight}px;"></div>
                </div>
                <span class="month-label">${item.month}</span>
            </div>
        `;
    }).join('');
    monthlyTrendChart.innerHTML = `
        <div class="chart-zoom-row">
            <span>缩放 ${zoomPercent}%</span>
            <div class="chart-zoom-buttons" aria-label="近 6 月趋势缩放">
                <button type="button" data-chart-zoom="monthly:out" aria-label="缩小柱状图">-</button>
                <button type="button" data-chart-zoom="monthly:reset" aria-label="重置柱状图缩放">100%</button>
                <button type="button" data-chart-zoom="monthly:in" aria-label="放大柱状图">+</button>
            </div>
        </div>
        <div class="bar-trend-body" style="grid-template-columns:repeat(${list.length}, minmax(${columnWidth}px, 1fr));">
            ${bars}
        </div>
    `;
    bindChartTooltips(monthlyTrendChart);
    bindChartWheelZoom(monthlyTrendChart, 'monthly');
    bindChartZoomButtons(monthlyTrendChart);
}

function bindChartWheelZoom(container, chart) {
    container.onwheel = (event) => {
        event.preventDefault();
        applyChartZoom(chart, event.deltaY < 0 ? 'in' : 'out');
    };
}

function applyChartZoom(chart, direction) {
    const keyMap = {
        daily: 'dailyTrendZoom',
        monthly: 'monthlyTrendZoom',
        pie: 'categoryPieZoom'
    };
    const key = keyMap[chart];
    if (!key) {
        return;
    }
    if (direction === 'reset') {
        state[key] = 1;
    } else {
        state[key] = direction === 'in'
            ? Math.min(3, Number((state[key] + 0.25).toFixed(2)))
            : Math.max(0.55, Number((state[key] - 0.25).toFixed(2)));
    }
    if (chart === 'daily') {
        renderDailyTrend();
    } else if (chart === 'monthly') {
        renderMonthlyTrend();
    } else {
        renderCategoryPieChart();
    }
}

function bindChartZoomButtons(container) {
    container.querySelectorAll('[data-chart-zoom]').forEach((button) => {
        button.addEventListener('click', () => {
            const [chart, direction] = button.dataset.chartZoom.split(':');
            applyChartZoom(chart, direction);
        });
    });
}

function bindChartTooltips(container) {
    container.querySelectorAll('[data-tooltip]').forEach((node) => {
        node.addEventListener('mouseenter', (event) => showChartTooltip(event, node.dataset.tooltip));
        node.addEventListener('mousemove', (event) => moveChartTooltip(event));
        node.addEventListener('mouseleave', hideChartTooltip);
    });
}

function showChartTooltip(event, text) {
    let tooltip = document.getElementById('chartTooltip');
    if (!tooltip) {
        tooltip = document.createElement('div');
        tooltip.id = 'chartTooltip';
        tooltip.className = 'chart-tooltip';
        document.body.appendChild(tooltip);
    }
    tooltip.innerHTML = escapeHtml(text || '').replaceAll('\n', '<br>');
    tooltip.hidden = false;
    moveChartTooltip(event);
}

function moveChartTooltip(event) {
    const tooltip = document.getElementById('chartTooltip');
    if (!tooltip || tooltip.hidden) {
        return;
    }
    tooltip.style.left = `${event.clientX + 14}px`;
    tooltip.style.top = `${event.clientY + 14}px`;
}

function hideChartTooltip() {
    const tooltip = document.getElementById('chartTooltip');
    if (tooltip) {
        tooltip.hidden = true;
    }
}

function renderWeekdayBreakdown() {
    const list = state.overview.weekdayBreakdown || [];
    if (!list.length) {
        weekdayList.innerHTML = '<div class="empty-state">没有足够数据生成工作日分布。</div>';
        return;
    }

    weekdayList.innerHTML = list.map((item) => `
        <article class="weekday-item" data-tooltip="${escapeHtml(`${item.label}\n支出：${formatCurrency(item.amount)}\n占比：${formatPercent(item.percent)}`)}">
            <div class="weekday-head">
                <strong>${item.label}</strong>
                <span>${formatCurrency(item.amount)} / ${formatPercent(item.percent)}</span>
            </div>
            <div class="weekday-track">
                <div class="weekday-fill" style="width:${Number(item.percent)}%;background:linear-gradient(90deg,#efb785 0%,#d57544 100%);"></div>
            </div>
        </article>
    `).join('');
    bindChartTooltips(weekdayList);
}

function renderCategoryBreakdown() {
    const list = state.overview.categoryBreakdown || [];
    if (!list.length) {
        breakdownList.innerHTML = '<div class="empty-state">当前周期还没有支出记录，新增几笔后这里会更直观。</div>';
        return;
    }

    breakdownList.innerHTML = list.map((item) => `
        <article class="breakdown-item" data-tooltip="${escapeHtml(`${item.name}\n支出：${formatCurrency(item.amount)}\n占比：${formatPercent(item.percent)}`)}">
            <div class="breakdown-head">
                <strong>${item.name}</strong>
                <span>${formatCurrency(item.amount)} / ${formatPercent(item.percent)}</span>
            </div>
            <div class="breakdown-track">
                <div class="breakdown-fill" style="width:${Number(item.percent)}%;background:${item.color};"></div>
            </div>
        </article>
    `).join('');
    bindChartTooltips(breakdownList);
}

function renderCategoryPieChart() {
    const list = (state.overview.categoryBreakdown || []).slice(0, 8);
    if (!list.length) {
        categoryPieChart.innerHTML = '<div class="empty-state">当前周期还没有支出数据。</div>';
        return;
    }

    const total = list.reduce((sum, item) => sum + Number(item.amount || 0), 0);
    let cumulative = 0;
    const radius = 78;
    const circumference = 2 * Math.PI * radius;
    const segments = list.map((item) => {
        const value = Number(item.amount || 0);
        const dash = total === 0 ? 0 : (value / total) * circumference;
        const tooltip = `${item.name}\n支出：${formatCurrency(item.amount)}\n占比：${formatPercent(item.percent)}`;
        const segment = `
            <circle class="pie-segment" r="${radius}" cx="100" cy="100" fill="transparent"
                    stroke="${item.color}" stroke-width="34"
                    stroke-dasharray="${dash} ${circumference - dash}"
                    stroke-dashoffset="${-cumulative}"
                    transform="rotate(-90 100 100)"
                    data-tooltip="${escapeHtml(tooltip)}"></circle>
        `;
        cumulative += dash;
        return segment;
    }).join('');
    const pieScale = state.categoryPieZoom;

    categoryPieChart.innerHTML = `
        <div class="pie-wrap">
            <svg viewBox="0 0 200 200" role="img" aria-label="支出分类饼图">
                <g transform="translate(100 100) scale(${pieScale}) translate(-100 -100)">
                    <circle r="${radius}" cx="100" cy="100" fill="transparent" stroke="#e8efec" stroke-width="34"></circle>
                    ${segments}
                    <circle r="48" cx="100" cy="100" fill="white"></circle>
                </g>
                <text x="100" y="96" text-anchor="middle" font-size="15" font-weight="700" fill="#162126">${formatCurrency(total)}</text>
                <text x="100" y="116" text-anchor="middle" font-size="12" fill="#64727b">支出合计</text>
            </svg>
        </div>
        <div class="pie-legend">
            ${list.map((item) => `
                <div class="pie-legend-item" data-tooltip="${escapeHtml(`${item.name}\n支出：${formatCurrency(item.amount)}\n占比：${formatPercent(item.percent)}`)}">
                    <span><i style="background:${item.color};"></i>${escapeHtml(item.name)}</span>
                    <strong>${formatPercent(item.percent)}</strong>
                </div>
            `).join('')}
        </div>
    `;
    bindChartTooltips(categoryPieChart);
    bindChartWheelZoom(categoryPieChart, 'pie');
}

function renderInsights() {
    const list = state.overview.insights || [];
    if (!list.length) {
        insightList.innerHTML = '<div class="empty-state">记账后这里会生成周期观察。</div>';
        return;
    }

    insightList.innerHTML = list.map((item, index) => `
        <article class="insight-item">
            <strong>观察 ${index + 1}</strong>
            <p>${item}</p>
        </article>
    `).join('');
}

function renderTopExpenses() {
    const list = state.overview.topExpenses || [];
    if (!list.length) {
        topExpenseList.innerHTML = '<div class="empty-state">当前周期还没有支出记录。</div>';
        return;
    }

    topExpenseList.innerHTML = list.map((item) => `
        <article class="top-expense-item">
            <strong>${formatCurrency(item.amount)}</strong>
            <div class="top-expense-meta">
                <span>${item.categoryName}</span>
                <span>${item.transactionDate}</span>
                <span>${item.note || '无备注'}</span>
            </div>
        </article>
    `).join('');
}

function renderAccountMiniList() {
    const list = state.overview.accountDistribution || [];
    if (!list.length) {
        accountMiniCount.textContent = '0 个账户';
        accountMiniTotal.textContent = formatCurrency(0);
        accountMiniList.innerHTML = '<div class="empty-state">暂无账户资产数据。</div>';
        return;
    }

    accountMiniCount.textContent = `${list.length} 个账户`;
    accountMiniTotal.textContent = formatCurrency(state.overview.summary.totalAsset);
    const visible = list.slice(0, 8);
    const maxBalance = Math.max(1, ...visible.map((item) => Math.abs(Number(item.balance))));
    accountMiniList.innerHTML = visible.map((item) => `
        <div class="account-mini-item" data-tooltip="${escapeHtml(`${item.name}\n余额：${formatCurrency(item.balance)}`)}">
            <div class="weekday-head">
                <strong title="${escapeHtml(item.name)}">${escapeHtml(item.name)}</strong>
                <span>${formatCurrency(item.balance)}</span>
            </div>
            <div class="account-track">
                <div class="account-fill ${Number(item.balance) < 0 ? 'negative' : ''}" style="width:${Math.max(8, (Math.abs(Number(item.balance)) / maxBalance) * 100)}%;"></div>
            </div>
        </div>
    `).join('') + (list.length > visible.length
        ? `<div class="account-mini-more">还有 ${list.length - visible.length} 个账户，可在总览图表中查看完整分布。</div>`
        : '');
    bindChartTooltips(accountMiniList);
}

function renderQuickNote() {
    const summary = state.overview.summary;
    const periodName = currentPeriodName();
    quickMonthLabel.textContent = state.overview.periodLabel || state.overview.month;
    quickNetLabel.textContent = summary.net >= 0
        ? `${periodName}结余 ${formatCurrency(summary.net)}，储蓄率 ${formatPercent(summary.savingRate)}`
        : `${periodName}超支 ${formatCurrency(Math.abs(Number(summary.net)))}，建议关注高频支出`;
}

function renderEntries() {
    if (!state.entries.length) {
        entryList.innerHTML = '<div class="empty-state">这个筛选条件下还没有账目，先新增一条记录试试。</div>';
        entryPagination.innerHTML = '';
        return;
    }

    const pageCount = Math.max(1, Math.ceil(state.entries.length / state.pageSize));
    state.entryPage = Math.min(state.entryPage, pageCount);
    const start = (state.entryPage - 1) * state.pageSize;
    const pageEntries = state.entries.slice(start, start + state.pageSize);

    entryList.innerHTML = `
        <div class="entry-table-wrap">
            <table class="entry-table">
                <thead>
                    <tr>
                        <th>日期</th>
                        <th>类型</th>
                        <th>分类</th>
                        <th>账户</th>
                        <th>备注</th>
                        <th class="amount-cell">金额</th>
                        <th>操作</th>
                    </tr>
                </thead>
                <tbody>
                    ${pageEntries.map((entry) => `
                        <tr>
                            <td>${entry.transactionDate}</td>
                            <td><span class="entry-type-chip ${entry.type === 'EXPENSE' ? 'expense' : 'income'}">${entry.type === 'EXPENSE' ? '支出' : '收入'}</span></td>
                            <td><span class="entry-tag"><i style="background:${entry.category.color};"></i>${escapeHtml(entry.category.name)}</span></td>
                            <td>${escapeHtml(entry.account.name)}</td>
                            <td class="note-cell" title="${escapeHtml(entry.note || '')}">${escapeHtml(entry.note || '无备注')}</td>
                            <td class="amount-cell ${entry.type === 'EXPENSE' ? 'expense' : 'income'}">${entry.type === 'EXPENSE' ? '-' : '+'}${formatCurrency(entry.amount)}</td>
                            <td>
                                <div class="table-actions">
                                    <button class="text-button" data-action="edit" data-id="${entry.id}">编辑</button>
                                    <button class="text-button danger" data-action="delete" data-id="${entry.id}">删除</button>
                                </div>
                            </td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        </div>
    `;
    renderEntryPagination(pageCount);

    entryList.querySelectorAll('[data-action="edit"]').forEach((button) => {
        button.addEventListener('click', () => startEditEntry(Number(button.dataset.id)));
    });
    entryList.querySelectorAll('[data-action="delete"]').forEach((button) => {
        button.addEventListener('click', () => deleteEntry(Number(button.dataset.id)));
    });
}

function renderEntryPagination(pageCount) {
    const start = (state.entryPage - 1) * state.pageSize + 1;
    const end = Math.min(state.entries.length, state.entryPage * state.pageSize);
    entryPagination.innerHTML = `
        <div class="pagination-summary">第 ${start}-${end} 条，共 ${state.entries.length} 条</div>
        <div class="pagination-actions">
            <button class="secondary-button" data-page="first" ${state.entryPage <= 1 ? 'disabled' : ''}>首页</button>
            <button class="secondary-button" data-page="prev" ${state.entryPage <= 1 ? 'disabled' : ''}>上一页</button>
            <label class="page-jump">
                <span>跳至</span>
                <input id="entryPageInput" type="number" min="1" max="${pageCount}" value="${state.entryPage}">
                <small>/ ${pageCount}</small>
            </label>
            <button class="secondary-button" data-page="next" ${state.entryPage >= pageCount ? 'disabled' : ''}>下一页</button>
            <button class="secondary-button" data-page="last" ${state.entryPage >= pageCount ? 'disabled' : ''}>末页</button>
        </div>
    `;
    entryPagination.querySelectorAll('button').forEach((button) => {
        button.addEventListener('click', () => {
            if (button.dataset.page === 'prev') {
                state.entryPage = Math.max(1, state.entryPage - 1);
            } else if (button.dataset.page === 'next') {
                state.entryPage = Math.min(pageCount, state.entryPage + 1);
            } else if (button.dataset.page === 'first') {
                state.entryPage = 1;
            } else if (button.dataset.page === 'last') {
                state.entryPage = pageCount;
            }
            renderEntries();
        });
    });
    const pageInput = document.getElementById('entryPageInput');
    pageInput.addEventListener('keydown', (event) => {
        if (event.key === 'Enter') {
            applyPageJump(pageInput, pageCount);
        }
    });
    pageInput.addEventListener('change', () => applyPageJump(pageInput, pageCount));
}

function applyPageJump(input, pageCount) {
    const nextPage = Math.min(pageCount, Math.max(1, Number(input.value || 1)));
    state.entryPage = nextPage;
    renderEntries();
}

async function previewImportFields() {
    const file = csvFilesInput.files && csvFilesInput.files[0];
    if (!file) {
        showMessage('请先选择 CSV 文件。');
        return;
    }

    const formData = new FormData();
    formData.append('file', file);
    try {
        const result = await withProgress('正在读取 CSV 字段...', () => apiFetch('/import-export/preview', {
            method: 'POST',
            body: formData
        }));
        populateMappingSelects(result.headers || [], result.suggestedMapping || {});
        importResult.classList.remove('empty-state');
        importResult.innerHTML = `
            <div class="result-line"><strong>${escapeHtml(result.fileName)}</strong><span>${escapeHtml(result.kind)}</span></div>
            <p>已读取 ${result.headers.length} 个字段，可直接使用推荐映射，也可以按自己的 CSV 结构调整。</p>
        `;
    } catch (error) {
        showError(error);
    }
}

function populateMappingSelects(headers, suggestedMapping) {
    Object.entries(mappingSelects).forEach(([key, select]) => {
        select.innerHTML = [
            '<option value="">自动识别 / 不使用</option>',
            ...headers.map((header) => `<option value="${escapeHtml(header)}">${escapeHtml(header)}</option>`)
        ].join('');
        if (suggestedMapping[key]) {
            select.value = suggestedMapping[key];
        }
    });
}

function collectMapping() {
    return Object.fromEntries(
        Object.entries(mappingSelects)
            .filter(([, select]) => select.value)
            .map(([key, select]) => [key, select.value])
    );
}

function renderImportResult(result) {
    importResult.classList.remove('empty-state');
    const stats = [
        ['新增账目', result.importedEntries],
        ['新增分类', result.importedCategories],
        ['新增账户', result.importedAccounts],
        ['重复跳过', result.skippedDuplicates],
        ['无效跳过', result.skippedInvalid],
        ['复杂数据跳过', result.skippedUnsupported]
    ];
    importResult.innerHTML = `
        <div class="import-stats">
            ${stats.map(([label, value]) => `<article><strong>${value}</strong><span>${label}</span></article>`).join('')}
        </div>
        ${(result.messages || []).map((item) => `<p>${escapeHtml(item)}</p>`).join('')}
    `;
}

async function generateAiSummary() {
    try {
        const result = await withProgress('正在请求 AI 总结...', () => apiFetch('/ai/summary', {
            method: 'POST',
            body: JSON.stringify({
                prompt: aiPromptInput.value.trim(),
                period: periodFilter.value,
                month: monthFilter.value,
                startDate: state.overview?.startDate || '',
                endDate: state.overview?.endDate || '',
                apiKey: aiApiKeyInput.value.trim()
            })
        }));
        aiSummaryResult.classList.remove('empty-state');
        aiSummaryResult.innerHTML = result.summary
            ? renderMarkdown(result.summary)
            : `<p>${escapeHtml(result.message || 'AI 总结接口已预留。')}</p>`;
    } catch (error) {
        showError(error);
    }
}

async function exportCsv() {
    const params = buildPeriodParams();
    if (typeFilter.value) {
        params.set('type', typeFilter.value);
    }
    appendEntrySearchParams(params);

    try {
        const response = await withProgress('正在生成导出文件...', () => fetch(`${API_BASE}/import-export/export?${params.toString()}`, {
            headers: state.token ? { Authorization: `Bearer ${state.token}` } : {}
        }));
        if (!response.ok) {
            const data = await response.json().catch(() => ({}));
            throw new Error(resolveErrorMessage(data));
        }
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `bookkeeper-export-${monthFilter.value || 'all'}.csv`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);
        showMessage('导出文件已生成。');
    } catch (error) {
        showError(error);
    }
}

function setEntryType(type) {
    state.entryType = type;
    document.querySelectorAll('[data-type]').forEach((button) => {
        button.classList.toggle('active', button.dataset.type === type);
    });
    updateCategoryOptions();
}

function setEditEntryType(type) {
    state.editEntryType = type;
    document.querySelectorAll('[data-edit-type]').forEach((button) => {
        button.classList.toggle('active', button.dataset.editType === type);
    });
    updateEditCategoryOptions();
}

function updateCategoryOptions() {
    const filtered = selectableCategories(state.entryType);
    if (!filtered.some((category) => String(category.id) === String(categorySelect.value))) {
        categorySelect.value = filtered[0] ? String(filtered[0].id) : '';
    }
    const selected = filtered.find((category) => String(category.id) === String(categorySelect.value));
    selectedCategoryText.textContent = selected ? categoryDisplayName(selected) : '选择分类';
    renderSubCategoryOptions(selected);
}

function updateAccountOptions() {
    if (!state.accounts.some((account) => String(account.id) === String(accountSelect.value))) {
        accountSelect.value = state.accounts[0] ? String(state.accounts[0].id) : '';
    }
    const selected = state.accounts.find((account) => String(account.id) === String(accountSelect.value));
    selectedAccountText.textContent = selected ? `${selected.name}（${formatCurrency(selected.currentBalance)}）` : '选择账户';
}

function updateEditCategoryOptions() {
    if (!editCategorySelect) {
        return;
    }
    const filtered = selectableCategories(state.editEntryType);
    const currentValue = editCategorySelect.value;
    if (filtered.some((category) => String(category.id) === String(currentValue))) {
        editCategorySelect.value = currentValue;
    } else if (filtered[0]) {
        editCategorySelect.value = String(filtered[0].id);
    } else {
        editCategorySelect.value = '';
    }
    const selected = filtered.find((category) => String(category.id) === String(editCategorySelect.value));
    editSelectedCategoryText.textContent = selected ? categoryDisplayName(selected) : '选择分类';
}

function updateEditAccountOptions() {
    if (!editAccountSelect) {
        return;
    }
    const currentValue = editAccountSelect.value;
    if (state.accounts.some((account) => String(account.id) === String(currentValue))) {
        editAccountSelect.value = currentValue;
    } else if (state.accounts[0]) {
        editAccountSelect.value = String(state.accounts[0].id);
    } else {
        editAccountSelect.value = '';
    }
    const selected = state.accounts.find((account) => String(account.id) === String(editAccountSelect.value));
    editSelectedAccountText.textContent = selected ? `${selected.name}（${formatCurrency(selected.currentBalance)}）` : '选择账户';
}

function renderSubCategoryOptions(category) {
    const categoryName = categoryDisplayName(category);
    const siblings = category?.parentName
        ? selectableCategories(category.type).filter((item) => item.parentName === category.parentName)
        : [];
    const siblingOptions = siblings
        .map(categoryDisplayName)
        .filter((name) => name && name !== categoryName);
    const matchedKey = Object.keys(subCategoryPresets).find((key) => categoryName.includes(key));
    const options = siblingOptions.length ? siblingOptions : (subCategoryPresets[matchedKey] || subCategoryPresets.default);
    subCategorySelect.innerHTML = [
        '<option value="">不选择二级分类</option>',
        ...options.map((item) => `<option value="${escapeHtml(item)}">${escapeHtml(item)}</option>`)
    ].join('');
}

function openSelectionModal(mode, target = 'create') {
    state.selectionMode = mode;
    state.selectionTarget = target;
    state.selectionSearch = '';
    selectionModal.classList.remove('hidden');
    selectionNameInput.value = '';
    selectionExtraInput.value = '0.00';
    selectionSearchInput.value = '';
    if (mode === 'category') {
        selectionTitle.textContent = '选择分类';
        selectionHint.textContent = '父分类只作为分组展示，点击下面的二级分类卡片完成选择。新增分类会写入当前分组。';
        selectionExtraField.classList.add('hidden');
        selectionCreateButton.textContent = '新增分类';
        renderSelectionTabs();
        renderSelectionContent();
    } else {
        selectionTitle.textContent = '选择账户';
        selectionHint.textContent = '可搜索，也可从现有账户下拉选择。新增账户会写入数据库。';
        selectionExtraField.classList.remove('hidden');
        selectionCreateButton.textContent = '新增账户';
        selectionTabs.innerHTML = '';
        renderSelectionContent();
    }
}

function closeSelectionModal() {
    selectionModal.classList.add('hidden');
}

function renderSelectionTabs() {
    const activeType = state.selectionTarget === 'edit' ? state.editEntryType : state.entryType;
    selectionTabs.innerHTML = `
        <button type="button" class="selection-tab ${activeType === 'EXPENSE' ? 'active' : ''}" data-type="EXPENSE">支出分类</button>
        <button type="button" class="selection-tab ${activeType === 'INCOME' ? 'active' : ''}" data-type="INCOME">收入分类</button>
    `;
    selectionTabs.querySelectorAll('.selection-tab').forEach((button) => {
        button.addEventListener('click', () => {
            if (state.selectionTarget === 'edit') {
                setEditEntryType(button.dataset.type);
            } else {
                setEntryType(button.dataset.type);
            }
            renderSelectionTabs();
            renderSelectionContent();
        });
    });
}

function renderSelectionContent() {
    if (state.selectionMode === 'category') {
        renderCategorySelectionGrid();
    } else if (state.selectionMode === 'account') {
        renderAccountSelectionGrid();
    }
}

function renderCategorySelectionGrid() {
    const activeType = state.selectionTarget === 'edit' ? state.editEntryType : state.entryType;
    const selectedId = currentSelectionValue('category');
    const list = selectableCategories(activeType)
        .filter((category) => matchesSelectionSearch(categoryDisplayName(category), category.parentName));
    renderSelectionQuickSelect(list, '选择现有分类');
    const groups = groupCategoriesForPicker(list, activeType);
    selectionGrid.innerHTML = groups.map((group) => `
        <section class="selection-group">
            <div class="selection-group-head">
                <strong>${escapeHtml(group.name)}</strong>
                <span>${group.items.length} 个二级分类</span>
            </div>
            <div class="selection-subgrid">
                ${group.items.map((category) => `
                    <button type="button" class="selection-card subcategory-card ${String(category.id) === String(selectedId) ? 'active' : ''}" data-id="${category.id}">
                        <span class="selection-icon" style="background:${category.color};"></span>
                        <strong>${escapeHtml(categoryDisplayName(category))}</strong>
                        <small>${escapeHtml(group.name)}</small>
                    </button>
                `).join('')}
            </div>
        </section>
    `).join('') || '<div class="empty-state">没有匹配的可选二级分类。</div>';
    selectionGrid.querySelectorAll('.selection-card').forEach((button) => {
        button.addEventListener('click', () => selectCurrentModalItem(button.dataset.id));
    });
}

function renderAccountSelectionGrid() {
    const list = state.accounts.filter((account) => matchesSelectionSearch(account.name));
    renderSelectionQuickSelect(list, '选择现有账户');
    const selectedId = currentSelectionValue('account');
    const groups = groupAccountsForPicker(list);
    selectionGrid.innerHTML = groups.map((group) => `
        <section class="selection-group">
            <div class="selection-group-head">
                <strong>${escapeHtml(group.name)}</strong>
                <span>${group.items.length} 个账户</span>
            </div>
            <div class="selection-subgrid account-subgrid">
                ${group.items.map((account) => `
                    <button type="button" class="selection-card account-card ${String(account.id) === String(selectedId) ? 'active' : ''}" data-id="${account.id}">
                        <span class="selection-icon account"></span>
                        <strong>${escapeHtml(account.name)}</strong>
                        <small>${formatCurrency(account.currentBalance)}</small>
                    </button>
                `).join('')}
            </div>
        </section>
    `).join('') || '<div class="empty-state">没有匹配的账户。</div>';
    selectionGrid.querySelectorAll('.selection-card').forEach((button) => {
        button.addEventListener('click', () => selectCurrentModalItem(button.dataset.id));
    });
}

function renderSelectionQuickSelect(list, placeholder) {
    selectionQuickSelect.innerHTML = [
        `<option value="">${placeholder}</option>`,
        ...list.map((item) => `<option value="${item.id}">${escapeHtml(categoryDisplayName(item) || item.name)}</option>`)
    ].join('');
}

function matchesSelectionSearch(...values) {
    const search = state.selectionSearch.toLowerCase();
    return !search || values.some((value) => String(value || '').toLowerCase().includes(search));
}

function selectableCategories(type) {
    return state.categories.filter((category) => category.type === type && categorySelectable(category));
}

function categorySelectable(category) {
    return category && category.selectable !== false && !isCategoryGroup(category) && !isDuplicateGroupLeaf(category);
}

function isCategoryGroup(category) {
    const name = category?.name || '';
    return Boolean(category?.groupCategory) || (name.length > 2 && name.startsWith('<') && name.endsWith('>'));
}

function categoryDisplayName(category) {
    if (!category) {
        return '';
    }
    if (category.displayName) {
        return category.displayName;
    }
    const name = category.name || '';
    return name.length > 2 && name.startsWith('<') && name.endsWith('>')
        ? name.slice(1, -1)
        : name;
}

function isDuplicateGroupLeaf(category) {
    if (!category || category.parentName) {
        return false;
    }
    const name = categoryDisplayName(category);
    return state.categories.some((item) => isCategoryGroup(item) && categoryDisplayName(item) === name);
}

function currentSelectionValue(mode) {
    if (mode === 'category') {
        return state.selectionTarget === 'edit' ? editCategorySelect.value : categorySelect.value;
    }
    return state.selectionTarget === 'edit' ? editAccountSelect.value : accountSelect.value;
}

function groupCategoriesForPicker(list, activeType) {
    const inferredParentById = new Map();
    let currentGroup = activeType === 'INCOME' ? '收入分类' : '常用支出';
    state.categories
        .filter((category) => category.type === activeType)
        .forEach((category) => {
            if (isCategoryGroup(category)) {
                currentGroup = categoryDisplayName(category);
                return;
            }
            inferredParentById.set(String(category.id), category.parentName || currentGroup);
        });

    const groups = new Map();
    list.forEach((category) => {
        const groupName = category.parentName || inferredParentById.get(String(category.id)) || (activeType === 'INCOME' ? '收入分类' : '常用支出');
        if (!groups.has(groupName)) {
            groups.set(groupName, []);
        }
        groups.get(groupName).push(category);
    });

    return Array.from(groups, ([name, items]) => ({ name, items }));
}

function groupAccountsForPicker(list) {
    const groups = new Map();
    list.forEach((account) => {
        const groupName = accountTypeLabel(account.type);
        if (!groups.has(groupName)) {
            groups.set(groupName, []);
        }
        groups.get(groupName).push(account);
    });
    return Array.from(groups, ([name, items]) => ({ name, items }));
}

function accountTypeLabel(type) {
    const labels = {
        CASH: '现金账户',
        BANK_CARD: '银行卡',
        DIGITAL_WALLET: '电子钱包'
    };
    return labels[type] || '其他账户';
}

function selectCurrentModalItem(id) {
    if (state.selectionMode === 'category') {
        if (state.selectionTarget === 'edit') {
            editCategorySelect.value = String(id);
            updateEditCategoryOptions();
        } else {
            categorySelect.value = String(id);
            updateCategoryOptions();
        }
    } else if (state.selectionMode === 'account') {
        if (state.selectionTarget === 'edit') {
            editAccountSelect.value = String(id);
            updateEditAccountOptions();
        } else {
            accountSelect.value = String(id);
            updateAccountOptions();
        }
    }
    closeSelectionModal();
}

async function createSelectionItem(event) {
    event.preventDefault();
    const name = selectionNameInput.value.trim();
    if (!name) {
        showMessage('名称不能为空。');
        return;
    }
    try {
        if (state.selectionMode === 'category') {
            const currentId = currentSelectionValue('category');
            const currentCategory = selectableCategories(state.selectionTarget === 'edit' ? state.editEntryType : state.entryType)
                .find((category) => String(category.id) === String(currentId));
            const created = await apiFetch('/categories', {
                method: 'POST',
                body: JSON.stringify({
                    name,
                    type: state.selectionTarget === 'edit' ? state.editEntryType : state.entryType,
                    color: '#64748b',
                    icon: name.slice(0, 1),
                    parentName: currentCategory?.parentName || null
                })
            });
            await loadCategories();
            if (state.selectionTarget === 'edit') {
                editCategorySelect.value = String(created.id);
                updateEditCategoryOptions();
            } else {
                categorySelect.value = String(created.id);
                updateCategoryOptions();
            }
            renderSelectionTabs();
            renderCategorySelectionGrid();
            showMessage('分类已新增。');
        } else {
            const created = await apiFetch('/accounts', {
                method: 'POST',
                body: JSON.stringify({
                    name,
                    type: 'DIGITAL_WALLET',
                    openingBalance: Number(selectionExtraInput.value || 0).toFixed(2)
                })
            });
            await loadAccounts();
            if (state.selectionTarget === 'edit') {
                editAccountSelect.value = String(created.id);
                updateEditAccountOptions();
            } else {
                accountSelect.value = String(created.id);
                updateAccountOptions();
            }
            renderAccountSelectionGrid();
            showMessage('账户已新增。');
        }
        selectionNameInput.value = '';
    } catch (error) {
        showError(error);
    }
}

function startEditEntry(id) {
    const entry = state.entries.find((item) => item.id === id);
    if (!entry) {
        return;
    }

    state.editingEntryId = id;
    setEditEntryType(entry.type);
    editEntryForm.elements.amount.value = entry.amount;
    editEntryForm.elements.transactionDate.value = entry.transactionDate;
    editEntryForm.elements.note.value = entry.note || '';
    editEntryForm.elements.categoryId.value = String(entry.category.id);
    editEntryForm.elements.accountId.value = String(entry.account.id);
    updateEditCategoryOptions();
    updateEditAccountOptions();
    editEntryModal.classList.remove('hidden');
}

function closeEditEntryModal() {
    editEntryModal.classList.add('hidden');
    state.editingEntryId = null;
    editEntryForm.reset();
}

async function deleteEntry(id) {
    if (!window.confirm('确认删除这条账目吗？')) {
        return;
    }

    try {
        await apiFetch(`/entries/${id}`, { method: 'DELETE' });
        showMessage('账目已删除。');
        await Promise.all([loadOverview(), loadEntries(), loadAccounts()]);
    } catch (error) {
        showError(error);
    }
}

function resetEntryForm() {
    entryForm.reset();
    entryForm.elements.transactionDate.value = today();
    setEntryType('EXPENSE');
    formTitle.textContent = '新增账目';
    submitEntryButton.textContent = '保存账目';
    updateAccountOptions();
}

function switchTab(tab) {
    document.querySelectorAll('.tab-button').forEach((button) => {
        button.classList.toggle('active', button.dataset.tab === tab);
    });
    loginForm.classList.toggle('hidden', tab !== 'login');
    registerForm.classList.toggle('hidden', tab !== 'register');
}

function switchToAuth() {
    authView.classList.remove('hidden');
    appView.classList.add('hidden');
}

function switchToApp() {
    authView.classList.add('hidden');
    appView.classList.remove('hidden');
}

function switchWorkspace(workspace) {
    state.activeWorkspace = workspace;
    document.querySelectorAll('.workspace-nav-button').forEach((button) => {
        button.classList.toggle('active', button.dataset.workspace === workspace);
    });
    document.querySelectorAll('[data-workspace-panel]').forEach((panel) => {
        panel.classList.toggle('active', panel.dataset.workspacePanel === workspace);
    });
    const copy = workspaceCopy[workspace] || workspaceCopy.overview;
    workspaceBadge.textContent = copy.badge;
    workspaceTitle.textContent = copy.title;
    workspaceSubtitle.textContent = copy.subtitle;
    showTransientProgress(`已切换到${workspaceTitle.textContent}`);
}

function showTransientProgress(text) {
    startProgress(text);
    window.setTimeout(finishProgress, 320);
}

function logout(showNotice = true) {
    state.token = '';
    state.user = null;
    localStorage.removeItem('bookkeeper_token');
    clearForms();
    resetEntryForm();
    switchToAuth();
    if (showNotice) {
        showMessage('已退出登录。');
    }
}

function clearForms() {
    loginForm.reset();
    registerForm.reset();
    renderLoginAccountOptions();
}

function renderLoginAccountOptions() {
    const options = state.availableAccounts || [];
    if (!options.length) {
        loginAccountSelect.innerHTML = '<option value="">暂无已注册账户</option>';
        loginAccountSelect.disabled = true;
        loginSubmitButton.disabled = true;
        loginHint.textContent = '当前还没有账户，请先切到“注册”创建一个账户。';
        return;
    }

    loginAccountSelect.disabled = false;
    loginSubmitButton.disabled = false;
    loginHint.textContent = '选择一个已经注册的账户后即可直接登录。';
    loginAccountSelect.innerHTML = [
        '<option value="">请选择账户</option>',
        ...options.map((item) => `<option value="${escapeHtml(item.accountName)}">${escapeHtml(item.displayName || item.accountName)}</option>`)
    ].join('');
}

async function apiFetch(path, options = {}, withAuth = true) {
    const isFormData = options.body instanceof FormData;
    const headers = {
        ...(isFormData ? {} : { 'Content-Type': 'application/json' }),
        ...(options.headers || {})
    };

    if (withAuth && state.token) {
        headers.Authorization = `Bearer ${state.token}`;
    }

    const response = await fetch(`${API_BASE}${path}`, {
        ...options,
        headers
    });

    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(resolveErrorMessage(data));
    }
    return data;
}

function resolveErrorMessage(data) {
    if (data.errors) {
        const firstError = Object.values(data.errors)[0];
        if (firstError) {
            return firstError;
        }
    }
    return data.message || '请求失败，请稍后重试。';
}

function dailyExpenseDayValue(day) {
    return day ? formatCurrency(day.expense) : '--';
}

function dailyExpenseDayNote(day, mode = '支出') {
    return day ? `${day.date} ${mode}第一名` : '当前筛选周期未找到支出记录';
}

function resolveDailyExpenseExtremes() {
    const fromBackend = state.overview?.dailyExpenseExtremes || {};
    if (fromBackend.maxExpenseDay || fromBackend.minExpenseDay) {
        return fromBackend;
    }

    const expenseDays = (state.overview?.dailyTrend || [])
        .map((item) => ({
            date: item.date,
            label: item.label,
            expense: Number(item.expense || 0)
        }))
        .filter((item) => item.expense > 0);

    if (!expenseDays.length) {
        return { maxExpenseDay: null, minExpenseDay: null };
    }

    return {
        maxExpenseDay: expenseDays.reduce((best, item) => item.expense > best.expense ? item : best, expenseDays[0]),
        minExpenseDay: expenseDays.reduce((best, item) => item.expense < best.expense ? item : best, expenseDays[0])
    };
}

function renderMarkdown(markdown) {
    const lines = String(markdown || '').replace(/\r\n/g, '\n').split('\n');
    const html = [];
    let paragraph = [];
    let listType = '';
    let listItems = [];

    const flushParagraph = () => {
        if (!paragraph.length) {
            return;
        }
        html.push(`<p>${renderMarkdownInline(paragraph.join(' '))}</p>`);
        paragraph = [];
    };
    const flushList = () => {
        if (!listItems.length) {
            return;
        }
        html.push(`<${listType}>${listItems.map((item) => `<li>${renderMarkdownInline(item)}</li>`).join('')}</${listType}>`);
        listType = '';
        listItems = [];
    };

    lines.forEach((line) => {
        const trimmed = line.trim();
        if (!trimmed) {
            flushParagraph();
            flushList();
            return;
        }

        const heading = trimmed.match(/^(#{1,3})\s+(.+)$/);
        const unordered = trimmed.match(/^[-*]\s+(.+)$/);
        const ordered = trimmed.match(/^\d+[.)]\s+(.+)$/);
        const quote = trimmed.match(/^>\s?(.+)$/);

        if (heading) {
            flushParagraph();
            flushList();
            const level = heading[1].length + 3;
            html.push(`<h${level}>${renderMarkdownInline(heading[2])}</h${level}>`);
            return;
        }
        if (unordered || ordered) {
            flushParagraph();
            const nextType = unordered ? 'ul' : 'ol';
            if (listType && listType !== nextType) {
                flushList();
            }
            listType = nextType;
            listItems.push((unordered || ordered)[1]);
            return;
        }
        if (quote) {
            flushParagraph();
            flushList();
            html.push(`<blockquote>${renderMarkdownInline(quote[1])}</blockquote>`);
            return;
        }

        flushList();
        paragraph.push(trimmed);
    });

    flushParagraph();
    flushList();
    return html.join('') || '<p>AI 没有返回可展示的分析内容，请稍后重试。</p>';
}

function renderMarkdownInline(text) {
    return escapeHtml(text)
        .replace(/`([^`]+)`/g, '<code>$1</code>')
        .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
        .replace(/__([^_]+)__/g, '<strong>$1</strong>')
        .replace(/\*([^*]+)\*/g, '<em>$1</em>')
        .replace(/_([^_]+)_/g, '<em>$1</em>')
        .replace(/\[([^\]]+)]\((https?:\/\/[^)\s]+|mailto:[^)\s]+)\)/g, (match, label, href) => {
            const safeHref = escapeHtml(href.replaceAll('&amp;', '&'));
            return `<a href="${safeHref}" target="_blank" rel="noopener noreferrer">${label}</a>`;
        });
}

function showMessage(message) {
    messageBox.hidden = false;
    messageBox.textContent = message;
}

function showError(error) {
    showMessage(error.message || '发生未知错误。');
}

function validateAccountName(accountName) {
    const normalized = (accountName || '').trim();
    if (!normalized) {
        return '账户名不能为空。';
    }
    if (normalized.length < 2 || normalized.length > 20) {
        return '账户名长度需为 2-20 位。';
    }
    if (!/^[\u4e00-\u9fa5A-Za-z0-9_-]+$/.test(normalized)) {
        return '账户名仅支持中文、字母、数字、下划线和短横线。';
    }
    return '';
}

function escapeHtml(value) {
    return String(value ?? '')
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;')
        .replaceAll("'", '&#39;');
}

function formatCurrency(value) {
    return new Intl.NumberFormat('zh-CN', {
        style: 'currency',
        currency: 'CNY'
    }).format(Number(value || 0));
}

function formatPercent(value) {
    return `${Number(value || 0).toFixed(1)}%`;
}

function formatSignedPercent(value) {
    const number = Number(value || 0);
    return `${number >= 0 ? '+' : ''}${number.toFixed(1)}%`;
}

function getCurrentMonthValue() {
    return new Date().toISOString().slice(0, 7);
}

function today() {
    return new Date().toISOString().slice(0, 10);
}
