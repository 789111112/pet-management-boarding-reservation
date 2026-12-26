package com.example.demo.service;

import com.example.demo.model.FosterOrder;
import com.example.demo.model.OrderStatus;
import com.example.demo.model.Sku;
import com.example.demo.repo.OrderRepository;
import com.example.demo.repo.SkuRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 可预约日历：以订单占用为依据计算每日剩余名额。
 * 待确认 / 待支付 / 寄养中 / 已完成四种状态视为占用。
 */
@Service
public class CalendarService {

    public static final List<OrderStatus> OCCUPY = List.of(
            OrderStatus.PENDING_CONFIRM, OrderStatus.PENDING_PAY,
            OrderStatus.ONGOING, OrderStatus.COMPLETED);

    private final OrderRepository orderRepository;
    private final SkuRepository skuRepository;

    public CalendarService(OrderRepository orderRepository, SkuRepository skuRepository) {
        this.orderRepository = orderRepository;
        this.skuRepository = skuRepository;
    }

    public int usedOn(Long skuId, LocalDate date) {
        return orderRepository.findOverlapping(skuId, OCCUPY, date, date).size();
    }

    public boolean available(Long skuId, LocalDate start, LocalDate end) {
        Sku sku = skuRepository.findById(skuId).orElse(null);
        if (sku == null || start == null || end == null || end.isBefore(start)) {
            return false;
        }
        int cap = sku.getDailyCapacity() == null ? 1 : sku.getDailyCapacity();
        LocalDate d = start;
        while (!d.isAfter(end)) {
            if (usedOn(skuId, d) >= cap) {
                return false;
            }
            d = d.plusDays(1);
        }
        return true;
    }

    /** 某月内每一天的占用情况，用于月历渲染 */
    public List<Map<String, Object>> monthCells(Long skuId, YearMonth month) {
        Sku sku = skuRepository.findById(skuId).orElse(null);
        int cap = sku == null || sku.getDailyCapacity() == null ? 1 : sku.getDailyCapacity();
        List<Map<String, Object>> cells = new ArrayList<>();
        LocalDate first = month.atDay(1);
        int blanks = first.getDayOfWeek().getValue() - 1;   // 周一为第一列
        for (int i = 0; i < blanks; i++) {
            Map<String, Object> b = new HashMap<>();
            b.put("blank", true);
            cells.add(b);
        }
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate d = month.atDay(day);
            int used = usedOn(skuId, d);
            Map<String, Object> c = new HashMap<>();
            c.put("blank", false);
            c.put("date", d);
            c.put("day", day);
            c.put("used", used);
            c.put("cap", cap);
            c.put("full", used >= cap);
            c.put("past", d.isBefore(LocalDate.now()));
            cells.add(c);
        }
        return cells;
    }

    /** 一段区间内被占满的日期 */
    public List<LocalDate> fullDates(Long skuId, LocalDate start, LocalDate end) {
        List<LocalDate> full = new ArrayList<>();
        if (start == null || end == null || end.isBefore(start)) {
            return full;
        }
        Sku sku = skuRepository.findById(skuId).orElse(null);
        int cap = sku == null || sku.getDailyCapacity() == null ? 1 : sku.getDailyCapacity();
        LocalDate d = start;
        while (!d.isAfter(end)) {
            if (usedOn(skuId, d) >= cap) {
                full.add(d);
            }
            d = d.plusDays(1);
        }
        return full;
    }

    /** 服务商端 workbench 用：今天到期的订单 */
    public List<FosterOrder> dueToday(Long providerId, LocalDate today) {
        return orderRepository.findByProviderIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                providerId, today, today);
    }
}
