package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repo.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 演示数据：三个角色账号、八家服务商、若干宠物与覆盖七种状态订单。
 * 空库时写入基础数据；每次启动补全店铺坐标与新增服务商（已存在则跳过）。
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository users;
    private final ProviderRepository providers;
    private final LicenseRepository licenses;
    private final SkuRepository skus;
    private final PetRepository pets;
    private final OrderRepository orders;
    private final LogRepository logs;
    private final ReviewRepository reviews;
    private final FavoriteRepository favorites;
    private final PasswordEncoder encoder;

    public DataSeeder(UserRepository users, ProviderRepository providers, LicenseRepository licenses,
                      SkuRepository skus, PetRepository pets, OrderRepository orders, LogRepository logs,
                      ReviewRepository reviews, FavoriteRepository favorites, PasswordEncoder encoder) {
        this.users = users;
        this.providers = providers;
        this.licenses = licenses;
        this.skus = skus;
        this.pets = pets;
        this.orders = orders;
        this.logs = logs;
        this.reviews = reviews;
        this.favorites = favorites;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (users.count() == 0) {
            seedBase();
        }
        ensureCoordinates();
        ensureExtraProviders();
    }

    /** 空库时写入完整的订单、宠物、评价等演示数据 */
    private void seedBase() {
        LocalDate today = LocalDate.now();

        AppUser owner = users.save(new AppUser("owner", encoder.encode("123456"), "叶子", Role.OWNER, "13800006677"));
        AppUser shop1 = users.save(new AppUser("shop", encoder.encode("123456"), "叶子家的宠物小屋", Role.SHOP, "13800006677"));
        AppUser shop2 = users.save(new AppUser("shop2", encoder.encode("123456"), "喵屋宠物寄养", Role.SHOP, "13900001122"));
        AppUser shop3 = users.save(new AppUser("shop3", encoder.encode("123456"), "汪汪之家", Role.SHOP, "13700003344"));
        AppUser shop4 = users.save(new AppUser("shop4", encoder.encode("123456"), "毛孩子公寓", Role.SHOP, "13600005566"));
        users.save(new AppUser("admin", encoder.encode("123456"), "平台管理员", Role.ADMIN, "02088886666"));

        Provider p1 = provider(shop1, "叶子家的宠物小屋", "家庭寄养", "广州市天河区体育西路108号A座502",
                "两层复式住宅，独立猫咪房与犬只活动区，每日两次遛弯，可提供每日照片与视频反馈。",
                4.9, 187, 3, 15, "叶晓琳", "138****6677", "两层复式 · 独立猫咪房", 1.2, CertStatus.PASS);
        Provider p2 = provider(shop2, "喵屋宠物寄养", "门店寄养", "广州市越秀区中山五路33号首层",
                "门店型寄养，恒温猫舍与监控全覆盖，提供基础健康观察与用药提醒服务。",
                4.6, 92, 6, 10, "陈小姐", "139****1122", "恒温猫舍 · 全天监控", 3.4, CertStatus.PENDING);
        Provider p3 = provider(shop3, "汪汪之家", "家庭寄养", "广州市海珠区江南大道中168号B座901",
                "独栋小院，适合中小型犬，每日户外活动两小时，接受短期与长期寄养。",
                4.7, 121, 2, 20, "王先生", "137****3344", "独栋小院 · 每日遛弯", 2.8, CertStatus.PASS);
        Provider p4 = provider(shop4, "毛孩子公寓", "门店寄养", "广州市荔湾区花地大道北66号",
                "公寓式寄养空间，猫犬分区，配备新风系统与独立隔离房，可接送。",
                4.8, 203, 8, 12, "李店长", "136****5566", "猫犬分区 · 新风系统", 0.9, CertStatus.PASS);

        long[] ids = {p1.getId(), p2.getId(), p3.getId(), p4.getId()};
        for (long pid : ids) {
            boolean pending = pid == p2.getId();
            CertStatus doc = pending ? CertStatus.PENDING : CertStatus.PASS;
            licenses.save(new License(pid, "BIZ", "营业执照", "市场监督管理局", doc));
            licenses.save(new License(pid, "EPI", "动物防疫条件合格证", "县级农业农村局", doc));
            licenses.save(new License(pid, "SITE", "场地证明", "不动产登记中心或出租方", doc));
            if (pending) {
                licenses.save(new License(pid, "VET", "执业兽医资格证书", "农业农村部", CertStatus.MISSING));
                licenses.save(new License(pid, "FIRE", "消防合格证明", "消防救援大队", CertStatus.MISSING));
            } else {
                licenses.save(new License(pid, "VET", "执业兽医资格证书", "农业农村部", CertStatus.UPLOADED));
                licenses.save(new License(pid, "FIRE", "消防合格证明", "消防救援大队", CertStatus.PASS));
            }
        }
        p2.setSubmittedAt(LocalDateTime.now().minusDays(3));

        Sku s11 = sku(p1.getId(), "标准猫房", new BigDecimal("68"), "猫", 3, "独立猫房，含每日清洁与两次陪玩");
        Sku s12 = sku(p1.getId(), "豪华猫别墅", new BigDecimal("98"), "猫", 2, "带观景窗与猫爬架，独立空调");
        Sku s13 = sku(p1.getId(), "小型犬日托", new BigDecimal("88"), "小型犬", 2, "含两次遛弯与基础训练");
        sku(p2.getId(), "恒温猫舍单间", new BigDecimal("75"), "猫", 6, "恒温猫舍，监控可随时查看");
        sku(p2.getId(), "猫舍双人间", new BigDecimal("120"), "猫", 3, "两只同住，含每日互动");
        sku(p3.getId(), "家庭寄养标准位", new BigDecimal("58"), "小型犬", 2, "家庭环境，每日户外两小时");
        sku(p3.getId(), "中大型犬寄养", new BigDecimal("108"), "中大型犬", 1, "独栋小院，单独活动空间");
        sku(p4.getId(), "公寓标准间", new BigDecimal("88"), "猫", 8, "新风系统，每日清洁");
        sku(p4.getId(), "公寓大床房", new BigDecimal("128"), "中大型犬", 4, "独立隔离房，可接送");

        Pet pet1 = pet(owner.getId(), "豆豆", "英短蓝白", "2 岁", "4.2 kg", true, "亲人、怕生", "无");
        Pet pet2 = pet(owner.getId(), "团子", "布偶", "1 岁", "3.6 kg", false, "粘人、爱叫", "对鸡肉过敏");

        FosterOrder o1 = order(owner.getId(), p1.getId(), s11.getId(), pet1.getId(), today.minusDays(5), today.plusDays(1), OrderStatus.ONGOING,
                new BigDecimal("68"), "请每天发一次照片");
        o1.setPaidAt(LocalDateTime.now().minusDays(6));
        logs.save(new FosterLog(o1.getId(), today.minusDays(4), "今天状态很好，吃完了整份猫粮，下午在猫爬架上睡了两小时。", null));
        logs.save(new FosterLog(o1.getId(), today.minusDays(2), "称重 4.2kg，排便正常，陪玩了半小时逗猫棒。", null));
        logs.save(new FosterLog(o1.getId(), today.minusDays(1), "有点想家，多抱了一会儿，晚上恢复正常进食。", null));

        FosterOrder o2 = order(owner.getId(), p1.getId(), s11.getId(), pet2.getId(), today.plusDays(2), today.plusDays(5), OrderStatus.PENDING_CONFIRM,
                new BigDecimal("68"), "团子第一次寄养，麻烦多拍视频");
        FosterOrder o3 = order(owner.getId(), p3.getId(), null, pet1.getId(), today.minusDays(30), today.minusDays(25), OrderStatus.COMPLETED,
                new BigDecimal("58"), null);
        o3.setReviewed(true);
        reviews.save(new Review(o3.getId(), p3.getId(), owner.getId(), 5, "王先生很细心，每天都有遛弯照片，豆豆回来状态很好。", "谢谢信任，随时欢迎豆豆再来。"));

        FosterOrder o4 = order(owner.getId(), p4.getId(), null, pet2.getId(), today.plusDays(7), today.plusDays(9), OrderStatus.PENDING_PAY,
                new BigDecimal("88"), null);
        FosterOrder o5 = order(owner.getId(), p1.getId(), s12.getId(), pet1.getId(), today.minusDays(12), today.minusDays(10), OrderStatus.CANCELLED,
                new BigDecimal("98"), "行程有变");
        FosterOrder o6 = order(owner.getId(), p3.getId(), null, pet2.getId(), today.minusDays(3), today.minusDays(1), OrderStatus.REJECTED,
                new BigDecimal("58"), null);
        o6.setRejectReason("当日已有犬只入住，猫舍空间不足，建议改期或选择其他服务商。");
        FosterOrder o7 = order(owner.getId(), p4.getId(), null, pet1.getId(), today.minusDays(20), today.minusDays(15), OrderStatus.AFTERSALE,
                new BigDecimal("88"), null);
        o7.setAftersaleReason("寄养期间出现轻微皮肤问题，申请部分退款。");

        reviews.save(new Review(null, p1.getId(), owner.getId(), 5, "环境干净，猫房独立，每天都有照片，很放心。", "感谢认可，会继续每日反馈。"));
        reviews.save(new Review(null, p1.getId(), owner.getId(), 4, "整体不错，接猫时间稍微等了一会儿。", null));
        reviews.save(new Review(null, p1.getId(), owner.getId(), 5, "第二次寄养，豆豆明显适应了。", "欢迎豆豆常来。"));
        reviews.save(new Review(null, p4.getId(), owner.getId(), 5, "公寓很干净，接送很准时。", "谢谢支持。"));

        favorites.save(new Favorite(owner.getId(), p1.getId()));
    }

    /** 给已有店铺补齐经纬度（按名称匹配，已设置则跳过） */
    private void ensureCoordinates() {
        Map<String, double[]> coords = new LinkedHashMap<>();
        coords.put("叶子家的宠物小屋", new double[]{23.1355, 113.3245});
        coords.put("喵屋宠物寄养", new double[]{23.1285, 113.2680});
        coords.put("汪汪之家", new double[]{23.0965, 113.2725});
        coords.put("毛孩子公寓", new double[]{23.0885, 113.2280});
        coords.put("安心狗狗寄养中心", new double[]{23.0755, 113.2200});
        coords.put("橘子猫舍", new double[]{23.0960, 113.3380});
        coords.put("小院宠物之家", new double[]{23.1400, 113.3450});
        coords.put("萌宠驿站", new double[]{23.1230, 113.2900});
        for (Provider p : providers.findAll()) {
            double[] c = coords.get(p.getName());
            if (c != null && (p.getLatitude() == null || p.getLongitude() == null)) {
                p.setLatitude(c[0]);
                p.setLongitude(c[1]);
                providers.save(p);
            }
        }
    }

    /** 补充四家服务商（店铺、五项资质、两个服务项目），已存在则跳过 */
    private void ensureExtraProviders() {
        addProvider("shop5", "安心狗狗寄养中心", "门店寄养", "广州市荔湾区芳村大道东88号首层",
                "独立犬舍与室内活动区，每日三次遛弯，寄养期间提供视频记录与健康观察。",
                4.6, 156, 5, 12, "周店长", "135****2211", "独立犬舍 · 每日视频", 23.0755, 113.2200,
                "狗狗标准间|78|小型犬|4|独立犬舍，含三次遛弯与喂食记录",
                "狗狗豪华间|118|中大型犬|2|大空间，可接送，含基础训练互动");

        addProvider("shop6", "橘子猫舍", "家庭寄养", "广州市海珠区赤岗北路12号A座701",
                "家庭式猫舍，单猫单间，猫爬架与观景窗齐备，支持喂药与老年猫照护。",
                4.9, 98, 3, 8, "林小姐", "136****7788", "家庭猫舍 · 单猫单间", 23.0960, 113.3380,
                "猫咪单间|72|猫|3|单猫单间，含每日两次陪玩与清洁",
                "猫咪亲子房|110|猫|2|两只同住，含喂药与健康记录");

        addProvider("shop7", "小院宠物之家", "家庭寄养", "广州市天河区岗顶龙口西路45号",
                "带院子的一楼住宅，适合中小型犬，白天自由活动，晚间室内休息。",
                4.5, 64, 4, 15, "刘先生", "137****9900", "一楼小院 · 白天自由活动", 23.1400, 113.3450,
                "小型犬日托|65|小型犬|3|含两次户外活动与喂食记录",
                "中型犬寄养|95|中大型犬|2|院子活动，单独休息区");

        addProvider("shop8", "萌宠驿站", "门店寄养", "广州市越秀区东山口庙前直街20号",
                "商场配套门店，猫犬分区，空调恒温，可短时寄养与日托，支持当天送取。",
                4.8, 210, 6, 10, "陈店长", "139****3344", "猫犬分区 · 当天可送取", 23.1230, 113.2900,
                "猫犬通用间|85|猫|6|独立隔间，含每日清洁与互动",
                "大床房|135|中大型犬|3|大空间，含两次遛弯");
    }

    private void addProvider(String username, String name, String type, String address, String intro,
                             double rating, int reviewCount, int dailyLimit, int responseMin,
                             String contact, String phone, String coverText, double lat, double lng,
                             String... skuSpecs) {
        if (providers.findByName(name).isPresent()) {
            return;
        }
        AppUser u = users.findByUsername(username).orElseGet(() ->
                users.save(new AppUser(username, encoder.encode("123456"), name, Role.SHOP, phone)));
        Provider p = provider(u, name, type, address, intro, rating, reviewCount, dailyLimit, responseMin,
                contact, phone, coverText, 0.0, CertStatus.PASS);
        p.setLatitude(lat);
        p.setLongitude(lng);
        providers.save(p);

        String[][] docs = {
                {"BIZ", "营业执照", "市场监督管理局", "PASS"},
                {"EPI", "动物防疫条件合格证", "县级农业农村局", "PASS"},
                {"SITE", "场地证明", "不动产登记中心或出租方", "PASS"},
                {"VET", "执业兽医资格证书", "农业农村部", "UPLOADED"},
                {"FIRE", "消防合格证明", "消防救援大队", "PASS"}};
        for (String[] d : docs) {
            licenses.save(new License(p.getId(), d[0], d[1], d[2], CertStatus.valueOf(d[3])));
        }
        for (String spec : skuSpecs) {
            String[] f = spec.split("\\|");
            sku(p.getId(), f[0], new BigDecimal(f[1]), f[2], Integer.parseInt(f[3]), f[4]);
        }
    }

    private Provider provider(AppUser shopUser, String name, String type, String address, String intro,
                              double rating, int reviewCount, int dailyLimit, int responseMin,
                              String contact, String phone, String coverText, double distance, CertStatus cert) {
        Provider p = new Provider();
        p.setShopUserId(shopUser.getId());
        p.setName(name);
        p.setFosterType(type);
        p.setAddress(address);
        p.setIntro(intro);
        p.setRating(rating);
        p.setReviewCount(reviewCount);
        p.setDailyLimit(dailyLimit);
        p.setResponseMin(responseMin);
        p.setContact(contact);
        p.setPhone(phone);
        p.setCoverText(coverText);
        p.setDistanceKm(distance);
        p.setCertStatus(cert);
        p.setSubmittedAt(LocalDateTime.now().minusDays(30));
        p.setAuditedAt(cert == CertStatus.PASS ? LocalDateTime.now().minusDays(28) : null);
        return providers.save(p);
    }

    private Sku sku(Long providerId, String name, BigDecimal price, String petType, int cap, String feature) {
        Sku s = new Sku();
        s.setProviderId(providerId);
        s.setName(name);
        s.setPrice(price);
        s.setPetType(petType);
        s.setDailyCapacity(cap);
        s.setEnabled(true);
        s.setFeature(feature);
        return skus.save(s);
    }

    private Pet pet(Long ownerId, String name, String breed, String age, String weight,
                    boolean vaccinated, String personality, String taboo) {
        Pet p = new Pet();
        p.setOwnerId(ownerId);
        p.setName(name);
        p.setBreed(breed);
        p.setAgeText(age);
        p.setWeight(weight);
        p.setVaccinated(vaccinated);
        p.setPersonality(personality);
        p.setTaboo(taboo);
        return pets.save(p);
    }

    private FosterOrder order(Long ownerId, Long providerId, Long skuId, Long petId, LocalDate start, LocalDate end,
                              OrderStatus status, BigDecimal price, String note) {
        FosterOrder o = new FosterOrder();
        int days = (int) (end.toEpochDay() - start.toEpochDay()) + 1;
        o.setOrderNo("FY" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", (int) (Math.random() * 9999)));
        o.setOwnerId(ownerId);
        o.setProviderId(providerId);
        o.setSkuId(skuId == null ? skus.findByProviderIdOrderByIdAsc(providerId).get(0).getId() : skuId);
        o.setPetId(petId);
        o.setStartDate(start);
        o.setEndDate(end);
        o.setDays(days);
        o.setUnitPrice(price);
        o.setTotal(price.multiply(BigDecimal.valueOf(days)));
        o.setStatus(status);
        o.setNote(note);
        o.setCreatedAt(LocalDateTime.now().minusDays((long) (Math.random() * 10)));
        o.setReviewed(false);
        return orders.save(o);
    }
}
