package dev.golibe_fx.pricing_currency_microservice.domain.specification;


import dev.golibe_fx.pricing_currency_microservice.domain.vo.CouponPromoType;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.time.Instant;
import java.util.Date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;


/**
 * Comprehensive test suite for CouponValidSpecification.
 *
 * Tests focuses on DDD principles targets business rules that coupons need to abide by (validation )  using specification pattern
 *
 *
 * @see CouponValidSpecification
 * @see Coupons
 *
 *
 *
 */
@DisplayName("CouponValidSpecification Tests")
public class CouponValidSpecificationTest {


    CouponValidSpecification specification =  new CouponValidSpecification();
    Coupons validCoupons = Coupons.createNew( "SUMMER2024", "SUMMER SALE!", CouponPromoType.PERCENTAGE, 100)
            .withPercentOff(20.0)
            .withStartDate(Date.from(Instant.now()))
            .withEndDate(new Date(1917840000000L))
            .withTimesUsed(30);


    @Test
    @DisplayName("Should Satisfy Specification when coupon is valid")
    public void shouldSatisfySpecificationWhenCouponIsValid() {

        // Act & Assert
        assertThat(specification.isSatisfiedBy(validCoupons)).isTrue();


    }



    @Test
    @DisplayName("Should return false when coupon name does note satisfy name pattern")
    public void shouldNotMeetSpecificationWhenCouponNameIsInvalid () {
        // Arrange
        Coupons invalidCouponName = Coupons.createNew(
                validCoupons.getCode(),
                "H",
                CouponPromoType.PERCENTAGE,
                validCoupons.getMax_users()
        ).withActiveStatus(true)
                .withStartDate(validCoupons.getStart_date().get())
                .withEndDate(validCoupons.getEnd_date().get())
                .withTimesUsed(validCoupons.getTimes_used());


        // Act and assert

        assertThat(specification.isSatisfiedBy(invalidCouponName)).isFalse();


    }


    @Test
    @DisplayName("Should return false when coupon code does not satisfy code pattern")
    public void shouldNotMeetSpecificationWhenCouponCodeIsInvalid() {
        // Arrange
        Coupons invalidCouponCode = Coupons.createNew(
                "SAVE20",
                "INVALID123",
                CouponPromoType.PERCENTAGE,
                validCoupons.getMax_users()
        ).withActiveStatus(true)
                .withStartDate(validCoupons.getStart_date().get())
                .withEndDate(validCoupons.getEnd_date().get())
                .withTimesUsed(validCoupons.getTimes_used());


        // Act and assert

        assertThat(specification.isSatisfiedBy(invalidCouponCode)).isFalse();


    }


    @Test
    @DisplayName("Should return false when coupon times used exceeds max users")
    public void shouldNotMeetSpecificationWhenTimesUsedExceedsMaxUsers() {
        // Arrange
        Coupons exceededUsageCoupon = Coupons.createNew(
                validCoupons.getCode(),
                validCoupons.getName(),
                CouponPromoType.PERCENTAGE,
                100
        ).withActiveStatus(true)
                .withStartDate(validCoupons.getStart_date().get())
                .withEndDate(validCoupons.getEnd_date().get())
                .withTimesUsed(101);


        // Act and assert

        assertThat(specification.isSatisfiedBy(exceededUsageCoupon)).isFalse();


    }


    @Test
    @DisplayName("Should return false when coupon times used equals max users")
    public void shouldNotMeetSpecificationWhenTimesUsedEqualsMaxUsers() {
        // Arrange
        Coupons fullyUsedCoupon = Coupons.createNew(
                validCoupons.getCode(),
                validCoupons.getName(),
                CouponPromoType.PERCENTAGE,
                50
        ).withActiveStatus(true)
                .withStartDate(validCoupons.getStart_date().get())
                .withEndDate(validCoupons.getEnd_date().get())
                .withTimesUsed(50);


        // Act and assert

        assertThat(specification.isSatisfiedBy(fullyUsedCoupon)).isFalse();


    }


    @Test
    @DisplayName("Should return false when coupon start date is in the future")
    public void shouldNotMeetSpecificationWhenStartDateIsInFuture() {
        // Arrange
        Coupons notYetStartedCoupon = Coupons.createNew(
                validCoupons.getCode(),
                validCoupons.getName(),
                CouponPromoType.PERCENTAGE,
                validCoupons.getMax_users()
        ).withActiveStatus(true)
                .withStartDate(new Date(System.currentTimeMillis() + 86400000L))
                .withEndDate(validCoupons.getEnd_date().get())
                .withTimesUsed(validCoupons.getTimes_used());


        // Act and assert

        assertThat(specification.isSatisfiedBy(notYetStartedCoupon)).isFalse();


    }


    @Test
    @DisplayName("Should return false when coupon end date is in the past")
    public void shouldNotMeetSpecificationWhenEndDateIsInPast() {
        // Arrange
        Coupons expiredCoupon = Coupons.createNew(
                validCoupons.getCode(),
                validCoupons.getName(),
                CouponPromoType.PERCENTAGE,
                validCoupons.getMax_users()
        ).withActiveStatus(true)
                .withStartDate(new Date(System.currentTimeMillis() - 172800000L))
                .withEndDate(new Date(System.currentTimeMillis() - 86400000L))
                .withTimesUsed(validCoupons.getTimes_used());


        // Act and assert

        assertThat(specification.isSatisfiedBy(expiredCoupon)).isFalse();


    }



    @Test
    @DisplayName("Should return false when coupon fields are null ")
    public void shouldNotMeetSpecificationWhenValuesAreNull () {

        //Act & Assert
        assertThatThrownBy(() ->  Coupons.createNew(null, null, null,1))
                .isInstanceOf(NullPointerException.class);


    }



    @Test
    @DisplayName("Should meet specifications for edge cases")
    public void shouldMeetSpecificationWithEdgeCases () {
        // Arrange
        /**
         * @param edgeCaseCoupon contains the following
         *
         *           exact start date
         *           exact end date
         *            One useage  left
         *
         */
        Coupons edgeCaseCoupon  = Coupons.createNew(
                        validCoupons.getCode(),
                        "SAVE2020",
                        CouponPromoType.PERCENTAGE,
                        100
                ).withActiveStatus(true)
                .withStartDate(new Date(System.currentTimeMillis()))
                .withEndDate(new Date(System.currentTimeMillis()))
                .withTimesUsed(99);


        // Act & assert


        assertThat(specification.isSatisfiedBy(edgeCaseCoupon)).isTrue();


    }










}
