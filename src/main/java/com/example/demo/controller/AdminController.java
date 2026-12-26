package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repo.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final ProviderRepository providers;
    private final LicenseRepository licenses;
    private final OrderRepository orders;
    private final SkuRepository skus;

    public AdminController(ProviderRepository providers, LicenseRepository licenses,
                           OrderRepository orders, SkuRepository skus) {
        this.providers = providers;
        this.licenses = licenses;
        this.orders = orders;
        this.skus = skus;
    }

    /* ---------------- 审核中心 ---------------- */
    @GetMapping("/audit")
    public String audit(@RequestParam(defaultValue = "onboard") String type,
                        @RequestParam(required = false) Long pid,
                        Model model) {
        List<Provider> pendingProviders = providers.findByCertStatusInOrderBySubmittedAtAsc(
                List.of(CertStatus.PENDING, CertStatus.REJECT));
        List<FosterOrder> aftersales = orders.findByStatus(OrderStatus.AFTERSALE);

        Provider cur = null;
        if (pid != null) {
            cur = providers.findById(pid).orElse(null);
        } else if (!pendingProviders.isEmpty()) {
            cur = pendingProviders.get(0);
        }
        FosterOrder curOrder = null;
        if ("aftersale".equals(type)) {
            curOrder = aftersales.isEmpty() ? null : aftersales.get(0);
        }
        model.addAttribute("type", type);
        model.addAttribute("providers", pendingProviders);
        model.addAttribute("aftersales", aftersales);
        model.addAttribute("cur", cur);
        model.addAttribute("curOrder", curOrder);
        model.addAttribute("licences", cur == null ? List.of() : licenses.findByProviderIdOrderByIdAsc(cur.getId()));
        model.addAttribute("orderCount", aftersales.size());
        return "admin-audit";
    }

    @PostMapping("/audit/{pid}/pass")
    public String pass(@PathVariable Long pid, @RequestParam(required = false) String opinion) {
        Provider p = providers.findById(pid).orElseThrow();
        p.setCertStatus(CertStatus.PASS);
        p.setAuditedAt(LocalDateTime.now());
        providers.save(p);
        licenses.findByProviderIdOrderByIdAsc(pid).forEach(l -> {
            if (l.getStatus() == CertStatus.PENDING || l.getStatus() == CertStatus.UPLOADED) {
                l.setStatus(CertStatus.PASS);
                l.setNote(opinion);
                licenses.save(l);
            }
        });
        return "redirect:/admin/audit";
    }

    @PostMapping("/audit/{pid}/reject")
    public String reject(@PathVariable Long pid, @RequestParam String opinion) {
        Provider p = providers.findById(pid).orElseThrow();
        p.setCertStatus(CertStatus.REJECT);
        p.setAuditedAt(LocalDateTime.now());
        providers.save(p);
        licenses.findByProviderIdOrderByIdAsc(pid).forEach(l -> {
            if (l.getStatus() == CertStatus.PENDING) {
                l.setStatus(CertStatus.REJECT);
                l.setNote(opinion);
                licenses.save(l);
            }
        });
        return "redirect:/admin/audit";
    }

    @PostMapping("/aftersale/{orderNo}/close")
    public String closeAftersale(@PathVariable String orderNo, @RequestParam String result) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        o.setStatus(OrderStatus.COMPLETED);
        o.setAftersaleReason((o.getAftersaleReason() == null ? "" : o.getAftersaleReason()) + " | 处理结论：" + result);
        orders.save(o);
        return "redirect:/admin/audit?type=aftersale";
    }

    /* ---------------- 统计大屏 ---------------- */
    @GetMapping("/stats")
    public String stats(@RequestParam(defaultValue = "30") int range,
                        @RequestParam(defaultValue = "全部区域") String area,
                        Model model) {
        List<FosterOrder> all = orders.findAll();
        LocalDate from = LocalDate.now().minusDays(range);
        List<FosterOrder> scoped = all.stream()
                .filter(o -> o.getCreatedAt() != null && !o.getCreatedAt().toLocalDate().isBefore(from))
                .toList();

        BigDecimal gmv = scoped.stream()
                .filter(o -> o.getStatus() == OrderStatus.ONGOING || o.getStatus() == OrderStatus.COMPLETED)
                .map(FosterOrder::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        long approved = providers.findByCertStatusOrderByRatingDesc(CertStatus.PASS).size();
        long pendingCount = providers.findByCertStatusInOrderBySubmittedAtAsc(
                List.of(CertStatus.PENDING, CertStatus.REJECT)).size();

        // 近六个月趋势
        List<Map<String, Object>> trend = new ArrayList<>();
        int max = 1;
        List<Integer> counts = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = YearMonth.now().minusMonths(i);
            int c = (int) all.stream().filter(o -> o.getCreatedAt() != null
                    && YearMonth.from(o.getCreatedAt()).equals(ym)).count();
            counts.add(c);
            max = Math.max(max, c);
        }
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = YearMonth.now().minusMonths(i);
            int idx = 5 - i;
            Map<String, Object> t = new HashMap<>();
            t.put("label", ym.getMonthValue() + " 月");
            t.put("count", counts.get(idx));
            t.put("h", Math.max(6, counts.get(idx) * 100 / max));
            trend.add(t);
        }

        // 服务类型占比
        Map<String, Integer> typeMap = new LinkedHashMap<>();
        for (FosterOrder o : all) {
            Sku s = o.getSkuId() == null ? null : skus.findById(o.getSkuId()).orElse(null);
            String t = s == null ? "未分类" : s.getPetType();
            typeMap.merge(t, 1, Integer::sum);
        }
        int total = all.isEmpty() ? 1 : all.size();
        List<Map<String, Object>> types = new ArrayList<>();
        typeMap.forEach((k, v) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("name", k);
            m.put("count", v);
            m.put("pct", v * 100 / total);
            types.add(m);
        });

        // 状态分布
        List<Map<String, Object>> statuses = new ArrayList<>();
        for (OrderStatus st : OrderStatus.values()) {
            int c = (int) all.stream().filter(o -> o.getStatus() == st).count();
            Map<String, Object> m = new HashMap<>();
            m.put("name", st.getLabel());
            m.put("count", c);
            m.put("pct", c * 100 / total);
            statuses.add(m);
        }

        model.addAttribute("range", range);
        model.addAttribute("area", area);
        model.addAttribute("orders", scoped.size());
        model.addAttribute("gmv", gmv);
        model.addAttribute("approved", approved);
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("trend", trend);
        model.addAttribute("types", types);
        model.addAttribute("statuses", statuses);
        return "admin-stats";
    }

    @GetMapping("/stats/export")
    public void export(@RequestParam(defaultValue = "30") int range, HttpServletResponse response) throws Exception {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=orders.csv");
        PrintWriter w = response.getWriter();
        w.write('\ufeff');
        w.println("订单号,服务商,状态,开始日期,结束日期,天数,金额,下单时间");
        LocalDate from = LocalDate.now().minusDays(range);
        for (FosterOrder o : orders.findAll()) {
            if (o.getCreatedAt() == null || o.getCreatedAt().toLocalDate().isBefore(from)) {
                continue;
            }
            Provider p = providers.findById(o.getProviderId()).orElse(null);
            w.printf("%s,%s,%s,%s,%s,%d,%s,%s%n", o.getOrderNo(),
                    p == null ? "-" : p.getName(), o.getStatusLabel(),
                    o.getStartDate(), o.getEndDate(), o.getDays(), o.getTotal(),
                    o.getCreatedAt().toString().replace('T', ' '));
        }
        w.flush();
    }
}
