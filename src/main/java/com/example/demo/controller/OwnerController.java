package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repo.*;
import com.example.demo.service.CalendarService;
import com.example.demo.service.ContextService;
import com.example.demo.service.Geo;
import com.example.demo.service.ReviewService;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Controller
public class OwnerController {

    private final ProviderRepository providers;
    private final SkuRepository skus;
    private final LicenseRepository licenses;
    private final ReviewRepository reviews;
    private final PetRepository pets;
    private final OrderRepository orders;
    private final LogRepository logs;
    private final FavoriteRepository favorites;
    private final CalendarService calendar;
    private final ContextService ctx;
    private final ReviewService reviewService;

    /** 未获取到宠主定位时的基准点：广州天河体育西路地铁站附近 */
    private static final double FALLBACK_LAT = 23.1312;
    private static final double FALLBACK_LNG = 113.3215;
    private static final String LOC_LAT = "ownerLat";
    private static final String LOC_LNG = "ownerLng";

    public OwnerController(ProviderRepository providers, SkuRepository skus, LicenseRepository licenses,
                           ReviewRepository reviews, PetRepository pets, OrderRepository orders,
                           LogRepository logs, FavoriteRepository favorites, CalendarService calendar,
                           ContextService ctx, ReviewService reviewService) {
        this.providers = providers;
        this.skus = skus;
        this.licenses = licenses;
        this.reviews = reviews;
        this.pets = pets;
        this.orders = orders;
        this.logs = logs;
        this.favorites = favorites;
        this.calendar = calendar;
        this.ctx = ctx;
        this.reviewService = reviewService;
    }

    /* ---------------- 定位：把浏览器坐标写入会话，用于按真实距离排序 ---------------- */
    @PostMapping("/location")
    @ResponseBody
    public String saveLocation(@RequestParam double lat, @RequestParam double lng, HttpSession session) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            return "invalid";
        }
        session.setAttribute(LOC_LAT, lat);
        session.setAttribute(LOC_LNG, lng);
        return "ok";
    }

    @PostMapping("/location/clear")
    public String clearLocation(HttpSession session) {
        session.removeAttribute(LOC_LAT);
        session.removeAttribute(LOC_LNG);
        return "redirect:/home";
    }

    private boolean located(HttpSession session) {
        return session != null && session.getAttribute(LOC_LAT) instanceof Double
                && session.getAttribute(LOC_LNG) instanceof Double;
    }

    private double[] userLocation(HttpSession session) {
        if (located(session)) {
            return new double[]{(Double) session.getAttribute(LOC_LAT), (Double) session.getAttribute(LOC_LNG)};
        }
        return new double[]{FALLBACK_LAT, FALLBACK_LNG};
    }

    /** 服务商有坐标就按宠主位置算直线距离，没有坐标时回退到预置值（仅演示数据兜底）。 */
    private double distanceTo(Provider p, double lat, double lng) {
        if (p.getLatitude() != null && p.getLongitude() != null) {
            return Geo.distanceKm(lat, lng, p.getLatitude(), p.getLongitude());
        }
        return p.getDistanceKm() == null ? 0: p.getDistanceKm();
    }

    /* ---------------- 首页：服务商检索 ---------------- */
    @GetMapping("/home")
    public String home(@RequestParam(required = false) String keyword,
                       @RequestParam(required = false) String petType,
                       @RequestParam(required = false) Integer maxPrice,
                       @RequestParam(defaultValue = "distance") String sort,
                       @RequestParam(defaultValue = "0") int page,
                       Authentication auth, HttpSession session, org.springframework.security.web.csrf.CsrfToken csrf,
                       Model model) {

        AppUser me = ctx.user(auth);
        Set<Long> favIds = new HashSet<>();
        favorites.findByOwnerId(me.getId()).forEach(f -> favIds.add(f.getProviderId()));

        boolean hasLoc = located(session);
        double[] me2 = userLocation(session);

        List<Map<String, Object>> items = new ArrayList<>();
        List<Provider> all = providers.findByCertStatusOrderByRatingDesc(CertStatus.PASS);
        for (Provider p : all) {
            List<Sku> list = skus.findByProviderIdAndEnabledTrueOrderByPriceAsc(p.getId());
            if (list.isEmpty()) {
                continue;
            }
            BigDecimal from = list.get(0).getPrice();
            Set<String> types = new LinkedHashSet<>();
            list.forEach(s -> types.add(s.getPetType()));

            if (keyword != null && !keyword.isBlank()
                    && !(p.getName().contains(keyword) || (p.getAddress() != null && p.getAddress().contains(keyword)))) {
                continue;
            }
            if (petType != null && !petType.isBlank() && !types.contains(petType)) {
                continue;
            }
            if (maxPrice != null && from.intValue() > maxPrice) {
                continue;
            }
            double dist = distanceTo(p, me2[0], me2[1]);
            Map<String, Object> m = new HashMap<>();
            m.put("p", p);
            m.put("from", from);
            m.put("types", types);
            m.put("fav", favIds.contains(p.getId()));
            m.put("dist", dist);
            m.put("distText", Geo.format(dist));
            m.put("distApprox", !(p.getLatitude() != null && p.getLongitude() != null));
            items.add(m);
        }

        Comparator<Map<String, Object>> cmp;
        switch (sort) {
            case "price" -> cmp = Comparator.comparing(m -> (BigDecimal) m.get("from"));
            case "rating" -> cmp = Comparator.comparing((Map<String, Object> m) -> (Double) ((Provider) m.get("p")).getRating()).reversed();
            default -> cmp = Comparator.comparing(m -> (Double) m.get("dist"));
        }
        items.sort(cmp);

        int size = 6;
        int total = items.size();
        int pages = Math.max(1, (total + size - 1) / size);
        int cur = Math.min(page, pages - 1);
        int fromIdx = Math.min(cur * size, total);
        int toIdx = Math.min(fromIdx + size, total);

        model.addAttribute("items", items.subList(fromIdx, toIdx));
        model.addAttribute("total", total);
        model.addAttribute("located", hasLoc);
        model.addAttribute("csrfToken", csrf == null ? "" : csrf.getToken());
        model.addAttribute("page", cur);
        model.addAttribute("pages", pages);
        model.addAttribute("keyword", keyword);
        model.addAttribute("petType", petType);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("sort", sort);
        model.addAttribute("petCount", pets.findByOwnerIdOrderByIdAsc(me.getId()).size());
        model.addAttribute("ongoingCount", orders.findByOwnerIdOrderByCreatedAtDesc(me.getId()).stream()
                .filter(o -> o.getStatus() == OrderStatus.ONGOING).count());
        return "home";
    }

    @PostMapping("/favorites/{providerId}/toggle")
    public String toggleFavorite(@PathVariable Long providerId, Authentication auth) {
        AppUser me = ctx.user(auth);
        favorites.findByOwnerIdAndProviderId(me.getId(), providerId).ifPresentOrElse(
                favorites::delete,
                () -> favorites.save(new Favorite(me.getId(), providerId)));
        return "redirect:/home";
    }

    /* ---------------- 服务商详情 ---------------- */
    @GetMapping("/providers/{id}")
    public String providerDetail(@PathVariable Long id,
                                 @RequestParam(required = false) Long skuId,
                                 @RequestParam(required = false) String month,
                                 Authentication auth, HttpSession session, Model model) {
        Provider p = providers.findById(id).orElseThrow();
        List<Sku> skuList = skus.findByProviderIdAndEnabledTrueOrderByPriceAsc(id);
        Long current = skuId != null ? skuId : skuList.stream().findFirst().map(Sku::getId).orElse(null);
        YearMonth ym = month == null || month.isBlank() ? YearMonth.now() : YearMonth.parse(month);
        boolean hasLoc = located(session);
        double[] me = userLocation(session);
        double dist = distanceTo(p, me[0], me[1]);
        model.addAttribute("distText", Geo.format(dist));
        model.addAttribute("distApprox", !(p.getLatitude() != null && p.getLongitude() != null));
        model.addAttribute("located", hasLoc);
        model.addAttribute("p", p);
        model.addAttribute("skus", skuList);
        model.addAttribute("currentSku", current);
        model.addAttribute("reviews", reviews.findByProviderIdOrderByCreatedAtDesc(id));
        model.addAttribute("licences", licenses.findByProviderIdOrderByIdAsc(id));
        model.addAttribute("cells", current == null ? List.of() : calendar.monthCells(current, ym));
        model.addAttribute("month", ym.toString());
        model.addAttribute("prevMonth", ym.minusMonths(1).toString());
        model.addAttribute("nextMonth", ym.plusMonths(1).toString());
        model.addAttribute("fav", favorites.findByOwnerIdAndProviderId(ctx.user(auth).getId(), id).isPresent());
        return "provider";
    }

    /* ---------------- 预约下单 ---------------- */
    @GetMapping("/booking/{skuId}")
    public String bookingPage(@PathVariable Long skuId,
                              @RequestParam(required = false) String start,
                              @RequestParam(required = false) String end,
                              Authentication auth, Model model) {
        Sku sku = skus.findById(skuId).orElseThrow();
        Provider p = providers.findById(sku.getProviderId()).orElseThrow();
        LocalDate s = parse(start);
        LocalDate e = parse(end);
        int days = (s != null && e != null && !e.isBefore(s)) ? (int) (e.toEpochDay() - s.toEpochDay()) + 1 : 0;

        model.addAttribute("sku", sku);
        model.addAttribute("p", p);
        model.addAttribute("pets", pets.findByOwnerIdOrderByIdAsc(ctx.user(auth).getId()));
        model.addAttribute("start", start);
        model.addAttribute("end", end);
        model.addAttribute("days", days);
        model.addAttribute("total", sku.getPrice().multiply(BigDecimal.valueOf(days)));
        model.addAttribute("fullDates", (s != null && e != null && days > 0) ? calendar.fullDates(skuId, s, e) : List.of());
        return "booking";
    }

    @PostMapping("/booking/{skuId}")
    public String submitBooking(@PathVariable Long skuId,
                                @RequestParam String start,
                                @RequestParam String end,
                                @RequestParam Long petId,
                                @RequestParam(required = false) String note,
                                Authentication auth, Model model) {
        Sku sku = skus.findById(skuId).orElseThrow();
        Provider p = providers.findById(sku.getProviderId()).orElseThrow();
        LocalDate s = parse(start);
        LocalDate e = parse(end);
        AppUser me = ctx.user(auth);
        List<Pet> myPets = pets.findByOwnerIdOrderByIdAsc(me.getId());

        String error = null;
        if (s == null || e == null || e.isBefore(s)) {
            error = "请选择有效的寄养日期区间";
        } else if (s.isBefore(LocalDate.now())) {
            error = "开始日期不能早于今天";
        } else if (!calendar.available(skuId, s, e)) {
            error = "所选区间内存在已约满的日期，请调整日期";
        }
        Pet pet = myPets.stream().filter(x -> x.getId().equals(petId)).findFirst().orElse(null);
        if (error == null && pet == null) {
            error = "请选择寄养宠物";
        }
        if (error == null && (pet.getWeight() == null || pet.getWeight().isBlank() || pet.getVaccinated() == null)) {
            error = "宠物档案缺少体重或疫苗信息，请先补全档案";
        }
        if (error != null) {
            int days = (s != null && e != null && !e.isBefore(s)) ? (int) (e.toEpochDay() - s.toEpochDay()) + 1 : 0;
            model.addAttribute("sku", sku);
            model.addAttribute("p", p);
            model.addAttribute("pets", myPets);
            model.addAttribute("start", start);
            model.addAttribute("end", end);
            model.addAttribute("days", days);
            model.addAttribute("total", sku.getPrice().multiply(BigDecimal.valueOf(days)));
            model.addAttribute("error", error);
            return "booking";
        }

        int days = (int) (e.toEpochDay() - s.toEpochDay()) + 1;
        FosterOrder o = new FosterOrder();
        o.setOrderNo(nextOrderNo());
        o.setOwnerId(me.getId());
        o.setProviderId(p.getId());
        o.setSkuId(skuId);
        o.setPetId(petId);
        o.setStartDate(s);
        o.setEndDate(e);
        o.setDays(days);
        o.setUnitPrice(sku.getPrice());
        o.setTotal(sku.getPrice().multiply(BigDecimal.valueOf(days)));
        o.setStatus(OrderStatus.PENDING_CONFIRM);
        o.setNote(note);
        o.setCreatedAt(java.time.LocalDateTime.now());
        o.setReviewed(false);
        orders.save(o);
        return "redirect:/orders/" + o.getOrderNo();
    }

    /* ---------------- 宠物档案 ---------------- */
    @GetMapping("/pets")
    public String pets(@RequestParam(required = false) Long edit, Authentication auth, Model model) {
        AppUser me = ctx.user(auth);
        model.addAttribute("pets", pets.findByOwnerIdOrderByIdAsc(me.getId()));
        model.addAttribute("editing", edit == null ? null : pets.findById(edit).orElse(null));
        return "pets";
    }

    @PostMapping("/pets/save")
    public String savePet(@RequestParam(required = false) Long id,
                          @RequestParam String name,
                          @RequestParam(required = false) String breed,
                          @RequestParam(required = false) String ageText,
                          @RequestParam(required = false) String weight,
                          @RequestParam(defaultValue = "false") boolean vaccinated,
                          @RequestParam(required = false) String personality,
                          @RequestParam(required = false) String taboo,
                          Authentication auth) {
        AppUser me = ctx.user(auth);
        Pet p = id == null ? new Pet() : pets.findById(id).orElse(new Pet());
        p.setOwnerId(me.getId());
        p.setName(name);
        p.setBreed(breed);
        p.setAgeText(ageText);
        p.setWeight(weight);
        p.setVaccinated(vaccinated);
        p.setPersonality(personality);
        p.setTaboo(taboo);
        pets.save(p);
        return "redirect:/pets";
    }

    @PostMapping("/pets/{id}/delete")
    public String deletePet(@PathVariable Long id) {
        pets.deleteById(id);
        return "redirect:/pets";
    }

    /* ---------------- 订单 ---------------- */
    @GetMapping("/orders")
    public String orders(@RequestParam(required = false) String status,
                         @RequestParam(required = false) String kw,
                         Authentication auth, Model model) {
        AppUser me = ctx.user(auth);
        List<FosterOrder> all = orders.findByOwnerIdOrderByCreatedAtDesc(me.getId());
        Map<String, Long> counts = new LinkedHashMap<>();
        for (OrderStatus st : OrderStatus.values()) {
            counts.put(st.name(), all.stream().filter(o -> o.getStatus() == st).count());
        }
        List<FosterOrder> list = all;
        if (status != null && !status.isBlank()) {
            OrderStatus st = OrderStatus.valueOf(status);
            list = all.stream().filter(o -> o.getStatus() == st).toList();
        }
        if (kw != null && !kw.isBlank()) {
            list = list.stream().filter(o -> o.getOrderNo().contains(kw)).toList();
        }
        model.addAttribute("orders", list);
        model.addAttribute("counts", counts);
        model.addAttribute("total", all.size());
        Map<Long, String> petNames = new HashMap<>();
        pets.findByOwnerIdOrderByIdAsc(me.getId()).forEach(p -> petNames.put(p.getId(), p.getName()));
        model.addAttribute("petNames", petNames);
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("status", status);
        model.addAttribute("kw", kw);
        return "orders";
    }

    @GetMapping("/orders/{orderNo}")
    public String orderDetail(@PathVariable String orderNo, Model model) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        Provider p = providers.findById(o.getProviderId()).orElseThrow();
        addSku(skus, o, model);
        model.addAttribute("o", o);
        model.addAttribute("p", p);
        model.addAttribute("pet", pets.findById(o.getPetId()).orElse(null));
        model.addAttribute("logs", logs.findByOrderIdOrderByLogDateDesc(o.getId()));
        Optional<Review> rv = reviews.findAll().stream().filter(r -> r.getOrderId() != null && r.getOrderId().equals(o.getId())).findFirst();
        model.addAttribute("review", rv.orElse(null));
        LocalDate deadline = o.getEndDate() == null ? null : o.getEndDate().plusDays(15);
        boolean canReview = o.getStatus() == OrderStatus.COMPLETED && !Boolean.TRUE.equals(o.getReviewed())
                && deadline != null && !LocalDate.now().isAfter(deadline);
        model.addAttribute("canReview", canReview);
        model.addAttribute("deadline", deadline);
        return "order-detail";
    }

    private void addSku(SkuRepository skus, FosterOrder o, Model model) {
        model.addAttribute("sku", skus.findById(o.getSkuId()).orElse(null));
    }

    @PostMapping("/orders/{orderNo}/pay")
    public String pay(@PathVariable String orderNo) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.PENDING_PAY) {
            o.setStatus(OrderStatus.ONGOING);
            o.setPaidAt(java.time.LocalDateTime.now());
            orders.save(o);
        }
        return "redirect:/orders/" + orderNo;
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public String cancel(@PathVariable String orderNo) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.PENDING_CONFIRM || o.getStatus() == OrderStatus.PENDING_PAY) {
            o.setStatus(OrderStatus.CANCELLED);
            orders.save(o);
        }
        return "redirect:/orders/" + orderNo;
    }

    @PostMapping("/orders/{orderNo}/aftersale")
    public String aftersale(@PathVariable String orderNo, @RequestParam String reason) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.COMPLETED) {
            o.setStatus(OrderStatus.AFTERSALE);
            o.setAftersaleReason(reason);
            orders.save(o);
        }
        return "redirect:/orders/" + orderNo;
    }

    @PostMapping("/orders/{orderNo}/review")
    public String review(@PathVariable String orderNo, @RequestParam int rating,
                         @RequestParam(required = false) String content, Authentication auth) {
        FosterOrder o = orders.findByOrderNo(orderNo).orElseThrow();
        if (o.getStatus() == OrderStatus.COMPLETED && !Boolean.TRUE.equals(o.getReviewed())) {
            reviewService.addReview(o, ctx.user(auth).getId(), rating, content);
        }
        return "redirect:/orders/" + orderNo;
    }

    private LocalDate parse(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(v, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (Exception e) {
            return null;
        }
    }

    private String nextOrderNo() {
        return "FY" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", new Random().nextInt(9000) + 1000);
    }
}



