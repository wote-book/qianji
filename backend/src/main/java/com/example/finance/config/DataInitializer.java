package com.example.finance.config;

import com.example.finance.account.dto.AccountRequest;
import com.example.finance.account.entity.Account;
import com.example.finance.account.service.AccountService;
import com.example.finance.admin.entity.LoginLog;
import com.example.finance.admin.entity.UsageEvent;
import com.example.finance.admin.mapper.LoginLogMapper;
import com.example.finance.admin.mapper.UsageEventMapper;
import com.example.finance.budget.dto.BudgetRequest;
import com.example.finance.budget.service.BudgetService;
import com.example.finance.category.entity.Category;
import com.example.finance.category.mapper.CategoryMapper;
import com.example.finance.category.service.CategoryService;
import com.example.finance.goal.dto.DepositRequest;
import com.example.finance.goal.dto.GoalRequest;
import com.example.finance.goal.entity.Goal;
import com.example.finance.goal.service.GoalService;
import com.example.finance.record.dto.RecordRequest;
import com.example.finance.record.mapper.RecordMapper;
import com.example.finance.record.service.RecordService;
import com.example.finance.user.entity.User;
import com.example.finance.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * 首次启动初始化：管理员、演示用户与近 4 个月演示数据。
 * 已存在则跳过，避免重复写入。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;
    private final AccountService accountService;
    private final RecordService recordService;
    private final RecordMapper recordMapper;
    private final BudgetService budgetService;
    private final GoalService goalService;
    private final LoginLogMapper loginLogMapper;
    private final UsageEventMapper usageEventMapper;
    private final com.example.finance.guardian.mapper.GuardianMapper guardianMapper;

    private static final String[][] MOCK_USERS = {
            {"chenxi", "陈曦", "EMPLOYEE"}, {"linyu", "林雨", "COLLEGE"}, {"wangzhe", "王哲", "BOSS"},
            {"zhaomin", "赵敏", "EMPLOYEE"}, {"sunhao", "孙浩", "COLLEGE"}, {"liqian", "李倩", "EMPLOYEE"},
            {"zhouyang", "周洋", "BOSS"}, {"wuqi", "吴琪", "MIDDLE_SCHOOL"}, {"xiaotong", "晓彤", "COLLEGE"},
            {"hejun", "何俊", "EMPLOYEE"}, {"luoyi", "罗一", "COLLEGE"}, {"cenjun", "岑君", "EMPLOYEE"},
            {"baixu", "白旭", "BOSS"}, {"tangning", "唐宁", "EMPLOYEE"}, {"youran", "悠然", "MIDDLE_SCHOOL"},
            {"shenyi", "沈逸", "COLLEGE"}, {"hanmei", "韩梅", "EMPLOYEE"}, {"guoqiang", "国强", "BOSS"},
            {"fangfang", "方芳", "EMPLOYEE"}, {"duyu", "杜宇", "MIDDLE_SCHOOL"}, {"moqi", "莫琪", "COLLEGE"},
            {"chenglin", "程林", "EMPLOYEE"}, {"xiaxu", "夏许", "OTHER"}, {"yiran", "亦然", "BOSS"}
    };
    private static final int[] MOCK_REG_OFFSETS = {58, 52, 45, 38, 30, 24, 18, 40, 5, 3};
    private static final int[] MOCK_STATUS = {1, 1, 1, 1, 1, 1, 0, 0, 1, 1};
    private static final boolean[] MOCK_RETENTION = {true, true, true, false, false, true, true, false, false, false};
    private static final int[][] MOCK_ACTIVE_OFFSETS = {
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 14, 15, 17, 20, 23, 26, 29},
            {0, 1, 2, 3, 4, 5, 6},
            {1, 3, 6, 9, 13, 18},
            {20, 22, 25, 28},
            {25, 28},
            {0, 2, 4, 9, 15},
            {1, 4, 8, 12, 20},
            {26, 29},
            {},
            {}
    };
    private static final String[][] MODULE_ACTIONS = {
            {"RECORD", "CREATE"}, {"RECORD", "VIEW"}, {"BUDGET", "VIEW"}, {"BUDGET", "UPDATE"},
            {"STATS", "VIEW"}, {"GOAL", "CREATE"}, {"BRIEF", "GENERATE"}, {"ACCOUNT", "VIEW"},
            {"CATEGORY", "CREATE"}, {"REPORT", "EXPORT"}, {"IMPORT", "CREATE"}, {"BACKUP", "EXPORT"}
    };

    @Value("${app.seed.enabled:true}")
    private boolean enabled;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        try {
            if (userMapper.selectByUsername("admin") == null) {
                createUser("admin", "admin123", "系统管理员", "ADMIN", null);
                log.info("已初始化管理员账号 admin / admin123");
            }
            if (userMapper.selectByUsername("demo") == null) {
                User demo = createUser("demo", "123456", "演示用户", "USER", "demo");
                seedDemoData(demo.getId());
                log.info("已初始化演示账号 demo / 123456");
            } else {
                User demo = userMapper.selectByUsername("demo");
                if (recordMapper.countByUser(demo.getId()) == 0) {
                    seedDemoData(demo.getId());
                }
            }
            if (userMapper.selectByUsername(MOCK_USERS[0][0]) == null) {
                seedMockUsers();
            } else {
                backfillMockUsers();
            }
            User demoUser = userMapper.selectByUsername("demo");
            if (demoUser != null && demoUser.getIdentity() == null) {
                userMapper.updateIdentity(demoUser.getId(), "EMPLOYEE");
            }
            seedGuardians();
            ensureDemoCurrentMonth();
        } catch (Exception e) {
            log.warn("种子数据初始化失败：{}", e.getMessage(), e);
        }
    }

    private User createUser(String username, String password, String nickname, String role, String answer) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname);
        user.setRole(role);
        user.setStatus(1);
        if (answer != null) {
            user.setSecurityQuestion("演示账号找回密码答案");
            user.setSecurityAnswer(passwordEncoder.encode(answer));
        }
        userMapper.insert(user);
        if ("USER".equals(role)) {
            categoryService.initPresets(user.getId());
        }
        return user;
    }

    private void seedDemoData(Long userId) {
        Account bank = accountService.create(userId,
                new AccountRequest("招商银行储蓄卡", "BANK", new BigDecimal("12000.00"), Boolean.FALSE));
        Account alipay = accountService.create(userId,
                new AccountRequest("支付宝", "ALIPAY", new BigDecimal("20000.00"), Boolean.FALSE));
        Account cash = accountService.create(userId,
                new AccountRequest("现金", "CASH", new BigDecimal("5000.00"), Boolean.FALSE));

        Random random = new Random(20260601L);
        YearMonth current = YearMonth.now();
        for (int offset = 3; offset >= 0; offset--) {
            YearMonth month = current.minusMonths(offset);
            boolean currentMonth = offset == 0;
            int lastDay = currentMonth ? Math.min(month.lengthOfMonth(), LocalDate.now().getDayOfMonth())
                    : month.lengthOfMonth();

            add(userId, bank, "工资", "INCOME", 15000, day(month, 1), "月度工资");
            add(userId, bank, "居住", "EXPENSE", 4500, day(month, 3), "房租");
            add(userId, bank, "居住", "EXPENSE", 260 + random.nextInt(180), day(month, 8), "水电燃气");
            for (int i = 0; i < 10; i++) {
                int d = 1 + random.nextInt(lastDay);
                add(userId, i % 3 == 0 ? cash : alipay, "餐饮", "EXPENSE",
                        18 + random.nextInt(90), day(month, d), "日常餐饮");
            }
            for (int i = 0; i < 6; i++) {
                int d = 1 + random.nextInt(lastDay);
                add(userId, alipay, "交通", "EXPENSE", 5 + random.nextInt(55),
                        day(month, d), "通勤交通");
            }
            for (int i = 0; i < 3; i++) {
                int d = 1 + random.nextInt(lastDay);
                add(userId, alipay, "购物", "EXPENSE", 100 + random.nextInt(500),
                        day(month, d), "生活用品");
            }
            add(userId, alipay, "娱乐", "EXPENSE", 60 + random.nextInt(240),
                    day(month, 12 + random.nextInt(10)), "电影与娱乐");
            if (offset % 2 == 0) {
                add(userId, bank, "医疗", "EXPENSE", 180 + random.nextInt(400),
                        day(month, 15), "药品与门诊");
                add(userId, bank, "理财收益", "INCOME", 120 + random.nextInt(300),
                        day(month, 20), "货币基金收益");
            }
        }

        String month = current.toString();
        budgetService.upsert(userId, new BudgetRequest(month, 0L, new BigDecimal("8000.00"), 80));
        budgetService.upsert(userId, new BudgetRequest(month, categoryId(userId, "EXPENSE", "餐饮"),
                new BigDecimal("2000.00"), 80));
        budgetService.upsert(userId, new BudgetRequest(month, categoryId(userId, "EXPENSE", "交通"),
                new BigDecimal("500.00"), 80));
        budgetService.upsert(userId, new BudgetRequest(month, categoryId(userId, "EXPENSE", "购物"),
                new BigDecimal("1000.00"), 80));
        budgetService.upsert(userId, new BudgetRequest(month, categoryId(userId, "EXPENSE", "居住"),
                new BigDecimal("5000.00"), 85));

        Goal travel = goalService.create(userId, new GoalRequest("旅行基金",
                new BigDecimal("20000.00"), current.minusMonths(2).atDay(1)));
        goalService.deposit(userId, travel.getId(), new DepositRequest(new BigDecimal("6000.00")));
        Goal emergency = goalService.create(userId, new GoalRequest("应急备用金",
                new BigDecimal("50000.00"), current.minusMonths(3).atDay(1)));
        goalService.deposit(userId, emergency.getId(), new DepositRequest(new BigDecimal("12000.00")));
    }

    private void add(Long userId, Account account, String categoryName, String type,
                     int amount, LocalDate date, String remark) {
        if (date == null) {
            return;
        }
        Long categoryId = categoryId(userId, type, categoryName);
        if (categoryId == null) {
            return;
        }
        recordService.create(userId, new RecordRequest(account.getId(), categoryId,
                BigDecimal.valueOf(amount), type, date, remark, null, true));
    }

    private Long categoryId(Long userId, String type, String name) {
        Category category = categoryMapper.selectByUserTypeName(userId, type, name);
        return category == null ? null : category.getId();
    }

    private LocalDate day(YearMonth month, int day) {
        if (day < 1 || day > month.lengthOfMonth()) {
            return null;
        }
        LocalDate date = month.atDay(day);
        return date.isAfter(LocalDate.now()) ? null : date;
    }

    private void seedMockUsers() {
        Random random = new Random(20261123L);
        String encoded = passwordEncoder.encode("123456");
        LocalDate today = LocalDate.now();
        List<User> created = new ArrayList<>();

        for (int i = 0; i < MOCK_USERS.length; i++) {
            User user = new User();
            user.setUsername(MOCK_USERS[i][0]);
            user.setNickname(MOCK_USERS[i][1]);
            user.setIdentity(MOCK_USERS[i][2]);
            user.setPassword(encoded);
            user.setRole("USER");
            user.setStatus(i < MOCK_STATUS.length ? MOCK_STATUS[i] : 1);
            userMapper.insert(user);
            int regOffset = i < MOCK_REG_OFFSETS.length ? MOCK_REG_OFFSETS[i] : 70 - Math.min(i - 10, 14) * 3;
            LocalDate regDate = today.minusDays(regOffset);
            userMapper.updateCreateTime(user.getId(),
                    regDate.atTime(8 + random.nextInt(10), random.nextInt(60)));
            created.add(user);
        }

        for (int i = 0; i < created.size(); i++) {
            int[] offsets = i < MOCK_ACTIVE_OFFSETS.length ? MOCK_ACTIVE_OFFSETS[i]
                    : new int[]{0, 2, 5, 9, 14, 20, 27};
            boolean retention = i < MOCK_RETENTION.length ? MOCK_RETENTION[i] : i % 2 == 0;
            int regOffset = i < MOCK_REG_OFFSETS.length ? MOCK_REG_OFFSETS[i] : 70 - Math.min(i - 10, 14) * 3;
            seedMockActivity(created.get(i), today.minusDays(regOffset), offsets, retention, random);
            ensureMockFinance(created.get(i));
        }
        log.info("已初始化 {} 个模拟用户与近 60 天行为数据", created.size());
    }

    private void seedMockActivity(User user, LocalDate regDate, int[] recentOffsets,
                                  boolean seedRetention, Random random) {
        if (recentOffsets.length == 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        Set<LocalDate> days = new TreeSet<>();
        for (int offset : recentOffsets) {
            LocalDate date = today.minusDays(offset);
            if (!date.isBefore(regDate)) {
                days.add(date);
            }
        }
        if (seedRetention) {
            for (int retentionDay : new int[]{1, 7, 30}) {
                LocalDate date = regDate.plusDays(retentionDay);
                if (!date.isAfter(today)) {
                    days.add(date);
                }
            }
        }
        if (days.isEmpty()) {
            return;
        }

        String ip = "192.168.1." + (10 + random.nextInt(200));
        LocalDateTime lastLogin = null;
        for (LocalDate date : days) {
            LocalDateTime loginTime = randomTime(date, random);

            LoginLog loginLog = new LoginLog();
            loginLog.setUserId(user.getId());
            loginLog.setUsername(user.getUsername());
            loginLog.setIp(ip);
            loginLog.setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/"
                    + (100 + random.nextInt(30)) + ".0");
            loginLog.setSuccess(1);
            loginLog.setCreateTime(loginTime);
            loginLogMapper.insert(loginLog);

            if (lastLogin == null || loginTime.isAfter(lastLogin)) {
                lastLogin = loginTime;
            }

            int eventCount = 2 + random.nextInt(3);
            for (int k = 0; k < eventCount; k++) {
                String[] moduleAction = MODULE_ACTIONS[random.nextInt(MODULE_ACTIONS.length)];
                LocalDateTime eventTime = loginTime.plusMinutes(1 + random.nextInt(90));
                if (eventTime.isAfter(LocalDateTime.now())) {
                    eventTime = LocalDateTime.now().minusMinutes(1 + random.nextInt(30));
                }
                if (eventTime.isBefore(date.atStartOfDay())) {
                    eventTime = date.atStartOfDay().plusMinutes(1);
                }

                UsageEvent event = new UsageEvent();
                event.setUserId(user.getId());
                event.setModule(moduleAction[0]);
                event.setAction(moduleAction[1]);
                event.setIp(ip);
                event.setCreateTime(eventTime);
                usageEventMapper.insert(event);
            }
        }
        userMapper.updateLastLogin(user.getId(), lastLogin, ip);
    }

    private void backfillMockUsers() {
        int index = 0;
        LocalDate today = LocalDate.now();
        Random random = new Random(20261201L);
        for (String[] mock : MOCK_USERS) {
            index++;
            User user = userMapper.selectByUsername(mock[0]);
            if (user == null) {
                user = new User();
                user.setUsername(mock[0]);
                user.setNickname(mock[1]);
                user.setIdentity(mock[2]);
                user.setPassword(passwordEncoder.encode("123456"));
                user.setRole("USER");
                user.setStatus(1);
                userMapper.insert(user);
                LocalDate regDate = today.minusDays(70 - Math.min(index, 14) * 3);
                userMapper.updateCreateTime(user.getId(), regDate.atTime(9, 12));
                seedMockActivity(user, regDate, new int[]{0, 2, 5, 9, 14, 20, 27}, index % 2 == 0, random);
            }
            if (user.getIdentity() == null) {
                userMapper.updateIdentity(user.getId(), mock[2]);
            }
            ensureMockFinance(user);
        }
    }

    /**
     * 给模拟用户补齐 4 个月账目，让"同身份对比"有真实分布可算。
     * 仅在用户没有任何流水时执行，重复启动不会重复写入。
     */
    private void ensureMockFinance(User user) {
        if (!"USER".equals(user.getRole()) || recordMapper.countByUser(user.getId()) > 0) {
            return;
        }
        try {
            categoryService.ensurePresets(user.getId());
            if (categoryMapper.selectByUserTypeName(user.getId(), "INCOME", "工资") == null) {
                log.warn("模拟用户 {} 缺少收入分类，跳过账目初始化", user.getUsername());
                return;
            }
            Account wallet = accountService.list(user.getId()).stream()
                    .filter((item) -> "日常钱包".equals(item.getAccName()))
                    .findFirst()
                    .orElseGet(() -> accountService.create(user.getId(),
                            new AccountRequest("日常钱包", "CASH", BigDecimal.ZERO, Boolean.FALSE)));

            String identity = user.getIdentity() == null ? "OTHER" : user.getIdentity();
            Random rnd = new Random(user.getId() * 7919L + 17);
            int incomeBase = switch (identity) {
                case "MIDDLE_SCHOOL" -> 800;
                case "COLLEGE" -> 2200;
                case "EMPLOYEE" -> 9000;
                case "BOSS" -> 22000;
                default -> 6000;
            };
            int monthlyIncome = incomeBase + (int) (user.getId() * 431 % 1600);
            double expenseRate = 0.55 + (user.getId() % 6) * 0.05;
            YearMonth current = YearMonth.now();

            for (int offset = 3; offset >= 0; offset--) {
                YearMonth month = current.minusMonths(offset);
                int lastDay = offset == 0
                        ? Math.min(month.lengthOfMonth(), LocalDate.now().getDayOfMonth())
                        : month.lengthOfMonth();

                add(user.getId(), wallet, "工资", "INCOME", monthlyIncome, day(month, 1), "月度收入");
                int housing = "EMPLOYEE".equals(identity) || "BOSS".equals(identity)
                        ? (int) (monthlyIncome * 0.30) : 0;
                if (housing > 0) {
                    add(user.getId(), wallet, "居住", "EXPENSE", housing, day(month, 3), "房租");
                }
                int other = Math.max(100, (int) (monthlyIncome * expenseRate) - housing);
                addMock(wallet, user.getId(), "餐饮", other * 38 / 100, 8, month, lastDay, rnd);
                addMock(wallet, user.getId(), "交通", other * 15 / 100, 4, month, lastDay, rnd);
                addMock(wallet, user.getId(), "购物", other * 22 / 100, 2, month, lastDay, rnd);
                addMock(wallet, user.getId(), "娱乐", other * 12 / 100, 1, month, lastDay, rnd);
                addMock(wallet, user.getId(), "医疗", other * 13 / 100, 1, month, lastDay, rnd);
            }
        } catch (Exception e) {
            log.warn("模拟用户 {} 账目初始化失败：{}", user.getUsername(), e.getMessage());
        }
    }

    private void addMock(Account account, Long userId, String category, int total, int parts,
                         YearMonth month, int lastDay, Random rnd) {
        if (total <= 0 || parts <= 0) {
            return;
        }
        int part = Math.max(1, total / parts);
        for (int i = 0; i < parts; i++) {
            int d = 1 + rnd.nextInt(Math.max(lastDay, 1));
            add(userId, account, category, "EXPENSE", part, day(month, d), "日常支出");
        }
    }

    private void seedGuardians() {
        User demo = userMapper.selectByUsername("demo");
        User chenxi = userMapper.selectByUsername("chenxi");
        User linyu = userMapper.selectByUsername("linyu");
        if (demo == null || chenxi == null || linyu == null) {
            return;
        }
        User guardian1 = ensureGuardian("jianhuren1", "监护人·张");
        User guardian2 = ensureGuardian("jianhuren2", "监护人·李");
        bind(guardian1, demo, true);
        bind(guardian1, chenxi, true);
        bind(guardian2, linyu, false);
    }

    private User ensureGuardian(String username, String nickname) {
        User existing = userMapper.selectByUsername(username);
        if (existing != null) {
            return existing;
        }
        User user = new User();
        user.setUsername(username);
        user.setNickname(nickname);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setRole("GUARDIAN");
        user.setStatus(1);
        userMapper.insert(user);
        return user;
    }

    private void bind(User guardian, User ward, boolean active) {
        if (guardianMapper.selectPair(guardian.getId(), ward.getId()) != null) {
            return;
        }
        com.example.finance.guardian.entity.GuardianBinding binding =
                new com.example.finance.guardian.entity.GuardianBinding();
        binding.setGuardianUserId(guardian.getId());
        binding.setWardUserId(ward.getId());
        binding.setStatus("PENDING");
        binding.setScopeJson(com.example.finance.guardian.service.GuardianService.SCOPE_DEFAULT);
        guardianMapper.insertBinding(binding);
        if (active) {
            guardianMapper.activate(binding.getId(), LocalDateTime.now());
        }
    }

    /**
     * 给演示账号补一笔当月数据，避免月初打开简报时本月全部为 0。
     * 当月已有任意流水时跳过，不会污染真实使用数据。
     */
    private void ensureDemoCurrentMonth() {
        User demo = userMapper.selectByUsername("demo");
        if (demo == null) {
            return;
        }
        YearMonth month = YearMonth.now();
        Map<String, Object> raw = recordMapper.sumByRange(demo.getId(), month.atDay(1), month.atEndOfMonth());
        BigDecimal income = BudgetService.toDecimal(raw.get("income"));
        BigDecimal expense = BudgetService.toDecimal(raw.get("expense"));
        if (income.add(expense).compareTo(BigDecimal.ZERO) > 0) {
            return;
        }
        Account wallet = accountService.list(demo.getId()).stream().findFirst().orElse(null);
        if (wallet == null) {
            return;
        }
        int lastDay = Math.min(month.lengthOfMonth(), LocalDate.now().getDayOfMonth());
        int[] days = {1, Math.max(1, lastDay - 1), lastDay};
        add(demo.getId(), wallet, "工资", "INCOME", 12000, month.atDay(1), "12 月工资");
        add(demo.getId(), wallet, "餐饮", "EXPENSE", 128, month.atDay(days[0]), "工作日午餐");
        add(demo.getId(), wallet, "餐饮", "EXPENSE", 76, month.atDay(days[1]), "晚饭");
        add(demo.getId(), wallet, "餐饮", "EXPENSE", 42, month.atDay(days[2]), "早餐");
        add(demo.getId(), wallet, "交通", "EXPENSE", 36, month.atDay(days[0]), "地铁");
        add(demo.getId(), wallet, "交通", "EXPENSE", 28, month.atDay(days[1]), "公交");
        add(demo.getId(), wallet, "购物", "EXPENSE", 399, month.atDay(days[1]), "日常用品");
        add(demo.getId(), wallet, "娱乐", "EXPENSE", 128, month.atDay(days[2]), "电影");
    }

    private LocalDateTime randomTime(LocalDate date, Random random) {
        if (date.equals(LocalDate.now())) {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime candidate = now.minusMinutes(10 + random.nextInt(120));
            return candidate.isBefore(date.atStartOfDay()) ? now.minusMinutes(1) : candidate;
        }
        return date.atTime(8 + random.nextInt(14), random.nextInt(60));
    }
}
