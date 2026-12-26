package com.example.demo.service;

import com.example.demo.model.FosterOrder;
import com.example.demo.model.Provider;
import com.example.demo.model.Review;
import com.example.demo.repo.OrderRepository;
import com.example.demo.repo.ProviderRepository;
import com.example.demo.repo.ReviewRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final ProviderRepository providers;
    private final OrderRepository orders;

    public ReviewService(ReviewRepository reviews, ProviderRepository providers, OrderRepository orders) {
        this.reviews = reviews;
        this.providers = providers;
        this.orders = orders;
    }

    public void addReview(FosterOrder o, Long ownerId, int rating, String content) {
        reviews.save(new Review(o.getId(), o.getProviderId(), ownerId, rating, content, null));
        o.setReviewed(true);
        orders.save(o);

        Provider p = providers.findById(o.getProviderId()).orElseThrow();
        List<Review> all = reviews.findByProviderIdOrderByCreatedAtDesc(p.getId());
        double avg = all.stream().mapToInt(Review::getRating).average().orElse(5.0);
        p.setRating(BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP).doubleValue());
        p.setReviewCount(all.size());
        providers.save(p);
    }
}
