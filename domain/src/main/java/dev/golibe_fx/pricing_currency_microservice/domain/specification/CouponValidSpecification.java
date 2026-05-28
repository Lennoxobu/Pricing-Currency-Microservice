package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;

import java.time.Instant;
import java.util.Date;
import java.util.regex.Pattern;

/**
 * Specification to validate if a coupon is valid for pricing operations.
 *
 * Checks business rules around coupon validity, expiration, usage limits, etc.
 */
public class CouponValidSpecification extends BaseSpecification<Coupons> {

    private static final Pattern CODE_PATTERN  =
            Pattern.compile("^(?=(?:.*[A-Za-z]){5,})(?=(?:.*\\d){2,}).+$");

    private static final Pattern NAME_PATTERN =
            Pattern.compile("^[A-Za-z0-9%! ]{3,}$");
    
    @Override
    public boolean isSatisfiedBy(Coupons candidate) {


        if (!CODE_PATTERN.matcher(candidate.getCode()).matches() )
                return false;

        if (!NAME_PATTERN.matcher(candidate.getName()).matches())
                return false;


        if (candidate.getTimes_used() >= candidate.getMax_users()) {
            return false;
        }

        Date currentDate = Date.from(Instant.now());

        if (candidate.getStart_date().isPresent() && currentDate.before(candidate.getStart_date().get())) {
            return false;
        }

        if (candidate.getEnd_date().isPresent() && currentDate.after(candidate.getEnd_date().get())) {
            return false;
        }

        return true;
    }
}
