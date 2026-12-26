package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repo.*;
import com.example.demo.service.CalendarService;
import com.example.demo.service.ContextService;
import com.example.demo.service.UploadService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Controller
@RequestMapping("/shop")
public class ShopController {

    private final ProviderRepository providers;
    private final LicenseRepository licenses;
    private final SkuRepository skus;
    private final OrderRepository orders;
    private final LogRepository logs;
    private final PetRepository pets;
    private final CalendarService calendar;
    private final ContextService ctx;
    private final UploadService uploads;

    public ShopController(ProviderRepository providers, LicenseRepository licenses, SkuRepository skus,
                          OrderRepository orders, LogRepository logs, PetRepository pets,
                          CalendarService calendar, ContextService ctx, UploadService uploads) {
        this.providers = providers;
        this.licenses = licenses;
        this.skus = skus;
        this.orders = orders;
        this.logs = logs;
        this.pets = pets;
        this.calendar = calendar;
        this.ctx = ctx;
        this.uploads = uploads;
    }

    private Provider me(Authentication auth) {
        Provider p = ctx.provider(auth);
        if (p == null) {
            throw new IllegalStateException("店铺信息缺失");
        }
        return p;
    }

    /* ---------------- 工作台 ---------------- */
    @GetMapping
    public String workbench(Authentication auth, Model model) {
        Provider p = me(auth);
        if (p.getCertStatus() != CertStatus.PASS) {
            return "redirect:/shop/onboard";
        }
        List<FosterOrder> pending = orders.findByProviderIdAndStatusOrderByCreatedAtAsc(p.getId(), OrderStatus.PENDING_CONFIRM);
        List<FosterOrder> ongoing = orders.findByProviderIdAndStatusOrderByCreatedAtAsc(p.getId(), OrderStatus.ONGOING);
        List<FosterOrder> all = orders.findByProviderIdOrderByCreatedAtDesc(p.getId());

        BigDecimal settle = all.stream()
                .filter(o -> o.getStatus() == OrderStatus.ONGOING || o.getStatus() == OrderStatus.COMPLETED)
                .map(FosterOrder::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Integer> trend = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = LocalDate.now().minusDays(i);
            int c = (int) all.stream().filter(o -> o.getStartDate() != null && o.getStartDate().equals(d)).count();
            trend.put(d.getMonthValue() + "/" + d.getDayOfMonth(), c);
        }

        model.addAttribute("p", p);
        model.addAttribute("pending", pending);
        model.addAttribute("ongoing", ongoing);
        model.addAttribute("due", calendar.dueToday(p.getId(), LocalDate.now()));
        model.addAttribute("settle", settle);
        model.addAttribute("trend", trend);
        model.addAttribute("unread", pending.size() + 2);
        return "shop-workbench";
    }

    /* ---------------- 入驻与资质 ---------------- */
    @GetMapping("/onboard")
    public String onboard(Authentication auth, Model model) {
        Provider p = me(auth);
        ensureLicences(p);
        model.addAttribute("p", p);
        model.addAttribute("licences", licenses.findByProviderIdOrderByIdAsc(p.getId()));
        model.addAttribute("step", stepOf(p));
        return "shop-onboard";
    }

    /** 资质清单固定五项，缺失项以“待补充”状态补出 */
    private void ensureLicences(Provider p) {
        String[][] defs = {
                {"BIZ", "营业执照", "市场监督管理局"},
                {"EPI", "动物防疫条件合格证", "县级农业农村局"},
                {"VET", "执业兽医资格证书", "农业农村部"},
                {"SITE", "场地证明", "不动产登记中心或出租方"},
                {"FIRE", "消防合格证明", "消防救援大队"}
        };
        for (String[] d : defs) {
            if (licenses.findByProviderIdAndType(p.getId(), d[0]).isEmpty()) {
                licenses.save(new License(p.getId(), d[0], d[1], d[2], CertStatus.MISSING));
            }
        }
    }

    private int stepOf(Provider p) {
        if (p.getCertStatus() == CertStatus.PASS || p.getCertStatus() == CertStatus.PENDING
                || p.getCertStatus() == CertStatus.REJECT) {
            return 3;
        }
        boolean profileDone = p.getAddress() != null && !p.getAddress().isBlank()
                && p.getContact() != null && !p.getContact().isBlank();
        return profileDone ? 2 : 1;
    }

    @PostMapping("/onboard/profile")
    public String saveProfile(Authentication auth,
                              @RequestParam String name,
                              @RequestParam String fosterType,
                              @RequestParam String contact,
                              @RequestParam String phone,
                              @RequestParam String address,
                              @RequestParam(required = false) String intro) {
        Provider p = me(auth);
        p.setName(name);
        p.setFosterType(fosterType);
        p.setContact(contact);
        p.setPhone(phone);
        p.setAddress(address);
        p.setIntro(intro);
        p.setCoverText(fosterType + " · " + (intro == null ? "" : intro));
        providers.save(p);
        return "redirect:/shop/onboard";
    }

    @PostMapping("/onboard/license")
    public String uploadLicense(Authentication auth,
                                @RequestParam String type,
                                @RequestParam String name,
                                @RequestParam String issuer,
                                @RequestParam MultipartFile file,
                                Model model) throws Exception {
        Provider p = me(auth);
        String url;
        try {
            url = uploads.save(file, "licence");
        } catch (IllegalArgumentException e) {
            return "redirect:/shop/onboard?error=" + java.net.URLEncoder.encode(e.getMessage(), "UTF-8");
        }
        License l = licenses.findByProviderIdAndType(p.getId(), type).stream().findFirst().orElseGet(License::new);
        l.setProviderId(p.getId());
        l.setType(type);
        l.setName(name);
        l.setIssuer(issuer);
        l.setFileUrl(url);
        l.setStatus(p.getCertStatus() == CertStatus.PENDING ? CertStatus.PENDING : CertStatus.UPLOADED);
        licenses.save(l);
        return "redirect:/shop/onboard";
    }

    @PostMapping("/onboard/submit")
    public String submitAudit(Authentication auth, Model model) {
        Provider p = me(auth);
        List<License> list = licenses.findByProviderIdOrderByIdAsc(p.getId());
        boolean hasBiz = list.stream().anyMatch(l -> "BIZ".equals(l.getType()) && l.getFileUrl() != null);
        if (!hasBiz) {
            return "redirect:/shop/onboard?error=" + java.net.URLEncoder.encode("请先上传营业执照", java.nio.charset.StandardCharsets.UTF_8);
        }
        p.setCertStatus(CertStatus.PENDING);
        p.setSubmittedAt(LocalDateTime.now());
        providers.save(p);
        list.forEach(l -> {
            if (l.getFileUrl() != null) {
                l.setStatus(CertStatus.PENDING);
                licenses.save(l);
            }
        });
        return "redirect:/shop/onboard";
    }

    /* ---------------- SKU 与接单日历 ---------------- */
    @GetMapping("/sku")
    public String skuPage(@RequestParam(required = false) Long skuId,
                          @RequestParam(required = false) String month,
                          Authentication auth, Model model) {
        Provider p = me(auth);
        if (p.getCertStatus() != CertStatus.PASS) {
            return "redirect:/shop/onboard";
        }
        List<Sku> list = skus.findByProviderIdOrderByIdAsc(p.getId());
        Long cur = skuId != null ? skuId : list.stream().findFirst().map(Sku::getId).orElse(null);
        YearMonth ym = month == null || month.isBlank() ? YearMonth.now() : YearMonth.parse(month);
        model.addAttribute("p", p);
        model.addAttribute("skus", list);
        model.addAttribute("currentSku", cur);
        model.addAttribute("cells", cur == null ? List.of() : calendar.monthCells(cur, ym));
        model.addAttribute("month", ym.toString());
        model.addAttribute("curSku", cur == null ? null : skus.findById(cur).orElse(null));
        return "shop-sku";
    }

    @PostMapping("/sku/save")
    public String saveSku(Authentication auth,
                          @RequestParam(required = false) Long id,
                          @RequestParam String name,
                          @RequestParam BigDecimal price,
                          @RequestParam String petType,
                          @RequestParam Integer dailyCapacity,
                          @RequestParam(required = false) String feature) {
        Provider p = me(auth);
        Sku s = id == null ? new Sku() : skus.findById(id).orElse(new Sku());
        s.setProviderId(p.getId());
        s.setName(name);
        s.setPrice(price);
        s.setPetType(petType);
        s.setDailyCapacity(dailyCapacity);
        s.setFeature(feature);
        if (s.getEnabled() == null) {
            s.setEnabled(true);
        }
        skus.save(s);
        return "redirect:/shop/sku";
    }

    @PostMapping("/sku/{id}/toggle")
    public String toggleSku(@PathVariable Long id) {
        Sku s = skus.findById(id).orElseThrow();
        s.setEnabled(!Boolean.TRUE.equals(s.getEnabled()));
        skus.save(s);
        return "redirect:/shop/sku";
    }

    @PostMapping("/sku/calendar")
    public String setCalendar(@RequestParam Long skuId,
                              @RequestParam Integer capacity,
                              @RequestParam(required = false) String month) {
        Sku s = skus.findById(skuId).orElseThrow();
        s.setDailyCapacity(capacity);
        skus.save(s);
        return "redirect:/shop/sku?skuId=" + skuId + (month == null ? "" : "&month=" + month);
    }

    /* ---------------- 订单处理与寄养日志 ---------------- */
    @GetMapping("/fulfill")
    public String fulfill(@RequestParam(required = false) String orderNo, Authentication auth, Model model) {
        Provider p = me(auth);
        if (p.getCertStatus() != CertStatus.PASS) {
            return "redirect:/shop/onboard";
        }
        List<FosterOrder> pending = orders.findByProviderIdAndStatusOrderByCreatedAtAsc(p.getId(), OrderStatus.PENDING_CONFIRM);
        List<FosterOrder> ongoing = orders.findByProviderIdAndStatusOrderByCreatedAtAsc(p.getId(), OrderStatus.ONGOING);
        FosterOrder cur = null;
        String curNo = orderNo;
        if (curNo == null && !pending.isEmpty()) {
            curNo = pending.get(0).getOrderNo();
        }
        if (curNo != null) {
            cur = orders.findByOrderNo(curNo).orElse(null);
        }
        model.addAttribute("p", p);
        model.addAttribute("pending", pending);
        model.addAttribute("ongoing", ongoing);
        model.addAttribute("cur", cur);
        model.addAttribute("pet", cur == null ? null : pets.findById(cur.getPetId()).orElse(null));
        model.addAttribute("sku", cur == null ? null : skus.findById(cur.getSkuId()).orElse(null));
        model.addAttribute("logs", cur == null ? List.of() : logs.findByOrderIdOrderByLogDateDesc(cur.getId()));
        return "shop-fulfill";
    }

    @PostMapping("/fulfill/{orderNo}/accept")
    public String accept(@PathVariable String orderNo) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.PENDING_CONFIRM) {
            o.setStatus(OrderStatus.PENDING_PAY);
            orders.save(o);
        }
        return "redirect:/shop/fulfill";
    }

    @PostMapping("/fulfill/{orderNo}/reject")
    public String reject(@PathVariable String orderNo, @RequestParam String reason) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.PENDING_CONFIRM) {
            if (reason == null || reason.isBlank()) {
                return "redirect:/shop/fulfill?orderNo=" + orderNo + "&error=1";
            }
            o.setStatus(OrderStatus.REJECTED);
            o.setRejectReason(reason);
            orders.save(o);
        }
        return "redirect:/shop/fulfill";
    }

    @PostMapping("/fulfill/{orderNo}/log")
    public String addLog(@PathVariable String orderNo,
                         @RequestParam String content,
                         @RequestParam(required = false, name = "images") List<MultipartFile> images,
                         Model model) throws Exception {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        List<String> saved = new ArrayList<>();
        if (images != null) {
            for (MultipartFile f : images) {
                if (f != null && !f.isEmpty()) {
                    try {
                        saved.add(uploads.save(f, "log"));
                    } catch (IllegalArgumentException e) {
                        return "redirect:/shop/fulfill?orderNo=" + orderNo + "&error="
                                + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
                    }
                }
            }
        }
        logs.save(new FosterLog(o.getId(), LocalDate.now(), content, saved.isEmpty() ? null : String.join(",", saved)));
        if (o.getStatus() == OrderStatus.ONGOING) {
            o.setStatus(OrderStatus.ONGOING);
        }
        return "redirect:/shop/fulfill?orderNo=" + orderNo;
    }
}
