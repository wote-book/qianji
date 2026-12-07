package com.example.finance.guardian.service;

import com.example.finance.budget.service.BudgetService;
import com.example.finance.common.IdentityLabels;
import com.example.finance.guardian.entity.GuardianBinding;
import com.example.finance.record.mapper.RecordMapper;
import com.example.finance.user.entity.User;
import com.example.finance.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 监护人洞察：只输出聚合与比例，默认不返回任何金额。
 * 金额是否可见完全取决于被监护人在 scope 中的授权。
 */
@Service
@RequiredArgsConstructor
public class GuardianInsightService {

    private final RecordMapper recordMapper;
    private final BudgetService budgetService;
    private final UserMapper userMapper;
    private final GuardianService guardianService;

    public Map<String, Object> insight(Long guardianUserId, Long wardUserId, String month) {
        GuardianBinding binding = guardianService.requireActiveBinding(guardianUserId, wardUserId);
        guardianService.recordAccess(binding);
        Map<String, Object> scope = guardianService.parseScope(binding.getScopeJson());

        User ward = userMapper.selectById(wardUserId);
        YearMonth ym = BudgetService.parseMonth(month);

        Map<String, Object> raw = recordMapper.sumByRange(wardUserId, ym.atDay(1), ym.atEndOfMonth());
        BigDecimal income = BudgetService.toDecimal(raw.get("income"));
        BigDecimal expense = BudgetService.toDecimal(raw.get("expense"));
        BigDecimal net = income.subtract(expense);

        YearMonth prevMonth = ym.minusMonths(1);
        Map<String, Object> prevRaw = recordMapper.sumByRange(wardUserId, prevMonth.atDay(1), prevMonth.atEndOfMonth());
        BigDecimal prevExpense = BudgetService.toDecimal(prevRaw.get("expense"));

        Map<String, Object> overview = new LinkedHashMap<>();
        boolean showAmount = Boolean.TRUE.equals(scope.get("exactAmount"));
        boolean showRange = Boolean.TRUE.equals(scope.get("incomeRange"));
        if (showAmount) {
            overview.put("income", income.setScale(2, RoundingMode.HALF_UP));
            overview.put("expense", expense.setScale(2, RoundingMode.HALF_UP));
            overview.put("net", net.setScale(2, RoundingMode.HALF_UP));
            overview.put("mode", "EXACT");
        } else if (showRange) {
            overview.put("incomeRange", range(income));
            overview.put("expenseRange", range(expense));
            overview.put("netRange", range(net));
            overview.put("mode", "RANGE");
        } else {
            overview.put("mode", "HIDDEN");
        }
        overview.put("netPositive", net.compareTo(BigDecimal.ZERO) >= 0);
        overview.put("savingsRate", income.compareTo(BigDecimal.ZERO) > 0
                ? net.multiply(BigDecimal.valueOf(100)).divide(income, 0, RoundingMode.HALF_UP)
                : null);
        overview.put("expenseChangeRate", changeRate(expense, prevExpense));

        List<Map<String, Object>> categories = new ArrayList<>();
        if (Boolean.TRUE.equals(scope.get("categoryRatio"))) {
            categories = categories(wardUserId, ym, expense, showAmount);
        }

        Map<String, Object> budget = null;
        if (Boolean.TRUE.equals(scope.get("budget"))) {
            Map<String, Object> exec = budgetService.execution(wardUserId, ym.toString());
            budget = new LinkedHashMap<>();
            budget.put("hasBudget", exec.get("hasBudget"));
            budget.put("ratio", exec.get("ratio"));
            budget.put("level", exec.get("level"));
            if (showAmount) {
                budget.put("limitAmt", exec.get("limitAmt"));
                budget.put("usedAmt", exec.get("usedAmt"));
                budget.put("remainAmt", exec.get("remainAmt"));
            }
        }

        List<Map<String, Object>> trend = new ArrayList<>();
        if (Boolean.TRUE.equals(scope.get("trend"))) {
            for (int i = 5; i >= 0; i--) {
                YearMonth m = ym.minusMonths(i);
                Map<String, Object> row = recordMapper.sumByRange(wardUserId, m.atDay(1), m.atEndOfMonth());
                BigDecimal mIncome = BudgetService.toDecimal(row.get("income"));
                BigDecimal mExpense = BudgetService.toDecimal(row.get("expense"));
                Map<String, Object> point = new LinkedHashMap<>();
                point.put("month", m.toString());
                point.put("savingsRate", mIncome.compareTo(BigDecimal.ZERO) > 0
                        ? mIncome.subtract(mExpense).multiply(BigDecimal.valueOf(100))
                        .divide(mIncome, 0, RoundingMode.HALF_UP)
                        : null);
                if (showAmount) {
                    point.put("net", mIncome.subtract(mExpense).setScale(2, RoundingMode.HALF_UP));
                }
                trend.add(point);
            }
        }

        Map<String, Object> insightResult = new LinkedHashMap<>();
        insightResult.put("month", month);
        insightResult.put("ward", Map.of(
                "id", wardUserId,
                "nickname", ward == null ? "用户" : ward.getNickname(),
                "identity", ward == null ? null : ward.getIdentity(),
                "identityLabel", IdentityLabels.label(ward == null ? null : ward.getIdentity())));
        insightResult.put("scope", scope);
        insightResult.put("overview", overview);
        insightResult.put("categories", categories);
        insightResult.put("budget", budget);
        insightResult.put("trend", trend);
        insightResult.put("insights", insights(categories, budget, net, overview));
        insightResult.put("advice", advice(ward == null ? null : ward.getIdentity()));
        insightResult.put("generatedAt", LocalDateTime.now());
        return insightResult;
    }

    private List<Map<String, Object>> categories(Long userId, YearMonth ym, BigDecimal expense, boolean showAmount) {
        List<Map<String, Object>> rows = recordMapper.sumByCategory(userId, ym.atDay(1), ym.atEndOfMonth(), "EXPENSE");
        Map<String, BigDecimal> prevRatio = previousRatios(userId, ym.minusMonths(1));

        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < Math.min(5, rows.size()); i++) {
            Map<String, Object> row = rows.get(i);
            String name = String.valueOf(row.get("categoryName"));
            BigDecimal amount = BudgetService.toDecimal(row.get("amount"));
            BigDecimal ratio = expense.compareTo(BigDecimal.ZERO) > 0
                    ? amount.multiply(BigDecimal.valueOf(100)).divide(expense, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", name);
            item.put("ratio", ratio);
            if (showAmount) {
                item.put("amount", amount.setScale(2, RoundingMode.HALF_UP));
            }
            BigDecimal prev = prevRatio.get(name);
            item.put("change", prev == null ? null : ratio.subtract(prev).setScale(1, RoundingMode.HALF_UP));
            result.add(item);
        }
        return result;
    }

    private Map<String, BigDecimal> previousRatios(Long userId, YearMonth month) {
        List<Map<String, Object>> rows = recordMapper.sumByCategory(
                userId, month.atDay(1), month.atEndOfMonth(), "EXPENSE");
        BigDecimal total = rows.stream()
                .map(r -> BudgetService.toDecimal(r.get("amount")))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, BigDecimal> map = new HashMap<>();
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            map.put(String.valueOf(row.get("categoryName")),
                    BudgetService.toDecimal(row.get("amount")).multiply(BigDecimal.valueOf(100))
                            .divide(total, 1, RoundingMode.HALF_UP));
        }
        return map;
    }

    private List<Map<String, Object>> insights(List<Map<String, Object>> categories, Map<String, Object> budget,
                                               BigDecimal net, Map<String, Object> overview) {
        List<Map<String, Object>> list = new ArrayList<>();

        if (budget != null && Boolean.TRUE.equals(budget.get("hasBudget"))) {
            if ("RED".equals(budget.get("level"))) {
                list.add(insight("HIGH", "本月已超出预算",
                        "预算执行率 " + budget.get("ratio") + "%，建议一起盘点固定支出。"));
            } else if ("YELLOW".equals(budget.get("level"))) {
                list.add(insight("MEDIUM", "预算接近上限",
                        "预算执行率 " + budget.get("ratio") + "%，后续支出需要留意。"));
            }
        } else if (budget != null) {
            list.add(insight("INFO", "尚未设置月度预算", "设置预算后可以更早发现超支趋势。"));
        }

        if (!categories.isEmpty()) {
            Map<String, Object> top = categories.get(0);
            BigDecimal ratio = (BigDecimal) top.get("ratio");
            Object change = top.get("change");
            if (ratio.compareTo(BigDecimal.valueOf(35)) >= 0) {
                String detail = "「" + top.get("name") + "」占本月支出的 " + ratio + "%";
                if (change != null && ((BigDecimal) change).compareTo(BigDecimal.ZERO) > 0) {
                    detail += "，较上月上升 " + change + " 个百分点";
                }
                list.add(insight("MEDIUM", "支出集中度偏高", detail + "，可以了解这笔开销的用途。"));
            }
        }

        if (net.compareTo(BigDecimal.ZERO) < 0) {
            list.add(insight("HIGH", "本月支出超过收入", "建议先压缩非必要开支，再一起制定下月计划。"));
        } else {
            Object rate = overview.get("savingsRate");
            if (rate != null && new BigDecimal(rate.toString()).compareTo(BigDecimal.valueOf(30)) >= 0) {
                list.add(insight("GOOD", "储蓄节奏良好", "本月储蓄率 " + rate + "%，值得肯定。"));
            }
        }
        return list;
    }

    private Map<String, Object> insight(String level, String title, String detail) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("level", level);
        map.put("title", title);
        map.put("detail", detail);
        return map;
    }

    private String advice(String identity) {
        if (identity == null) {
            return "可以从不增加压力的一个小目标开始，例如每周固定存下一笔。";
        }
        return switch (IdentityLabels.label(identity)) {
            case "中学生" -> "建议先从固定零花钱额度开始，把每周剩余存入独立账户，培养储蓄习惯。";
            case "大学生" -> "建议给聚餐和购物设置每周上限，兼职收入优先转入储蓄，而不是直接用于消费。";
            case "上班族" -> "建议关注房租与固定订阅的占比，先确保每月结余率不低于 20%。";
            case "老板 / 个体" -> "建议将个人账户与经营账户分开，并预留至少 3 个月现金流作为缓冲。";
            default -> "建议从固定一笔小额储蓄开始，逐步建立可坚持的记账节奏。";
        };
    }

    private BigDecimal changeRate(BigDecimal current, BigDecimal base) {
        if (base.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return current.subtract(base).multiply(BigDecimal.valueOf(100))
                .divide(base, 0, RoundingMode.HALF_UP);
    }

    /** 金额区间化：监护人默认只看到量级，看不到具体数字。 */
    private String range(BigDecimal value) {
        BigDecimal abs = value.abs();
        String prefix = value.compareTo(BigDecimal.ZERO) < 0 ? "负 " : "";
        if (abs.compareTo(BigDecimal.valueOf(1000)) < 0) {
            return prefix + "1 千以内";
        }
        if (abs.compareTo(BigDecimal.valueOf(3000)) < 0) {
            return prefix + "1–3 千";
        }
        if (abs.compareTo(BigDecimal.valueOf(5000)) < 0) {
            return prefix + "3–5 千";
        }
        if (abs.compareTo(BigDecimal.valueOf(10000)) < 0) {
            return prefix + "5 千–1 万";
        }
        if (abs.compareTo(BigDecimal.valueOf(30000)) < 0) {
            return prefix + "1–3 万";
        }
        return prefix + "3 万以上";
    }
}
