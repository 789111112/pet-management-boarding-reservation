package com.example.demo.repo;

import com.example.demo.model.FosterOrder;
import com.example.demo.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<FosterOrder, Long> {

    Optional<FosterOrder> findByOrderNo(String orderNo);

    List<FosterOrder> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<FosterOrder> findByProviderIdOrderByCreatedAtDesc(Long providerId);

    List<FosterOrder> findByProviderIdAndStatusOrderByCreatedAtAsc(Long providerId, OrderStatus status);

    List<FosterOrder> findByStatus(OrderStatus status);

    List<FosterOrder> findByProviderIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long providerId, LocalDate end, LocalDate start);

    @Query("select o from FosterOrder o where o.skuId = :skuId and o.status in :statuses " +
           "and o.startDate <= :end and o.endDate >= :start")
    List<FosterOrder> findOverlapping(@Param("skuId") Long skuId,
                                      @Param("statuses") List<OrderStatus> statuses,
                                      @Param("start") LocalDate start,
                                      @Param("end") LocalDate end);

    long countByProviderIdAndStatus(Long providerId, OrderStatus status);
}
