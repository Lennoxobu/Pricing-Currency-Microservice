package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.VotePrice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


/**
 * Comprehensive test suite for VotePriceSpecification.
 *
 * Tests the VotePriceSpecification following DDD principles with focus on
 * business rule validation and specification pattern behavior
 *
 * @see VotePriceSpecification
 * @see VotePrice
 */
@DisplayName("VotePriceSpecification Tests")
public class VotePriceSpecificationTest {

    private final CurrencyAllowedSpecification currencyAllowedSpec = new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));

    private VotePriceSpecification specification;
    private Money validMoney;

    @BeforeEach
    void setUp() {

        specification = new VotePriceSpecification();
        validMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);
    }

    @Test
    @DisplayName("Should satisfy specification with valid vote price without cap")
    void shouldSatisfySpecificationWithValidVotePriceWithoutCap() {
        // Arrange
        VotePrice validVotePrice = VotePrice.create(validMoney, 5, 1);

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should satisfy specification with valid vote price with cap")
    void shouldSatisfySpecificationWithValidVotePriceWithCap() {
        // Arrange
        VotePrice validVotePrice = VotePrice.createWithCap(validMoney, 5, 2, 20);

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should not satisfy specification when minQty is less than stepQty")
    void shouldNotSatisfySpecificationWhenMinQtyIsLessThanStepQty() {
        // Arrange
        VotePrice invalidVotePrice = VotePrice.create(validMoney, 2, 5); // minQty < stepQty

        // Act
        boolean result = specification.isSatisfiedBy(invalidVotePrice);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should satisfy specification when minQty equals stepQty")
    void shouldSatisfySpecificationWhenMinQtyEqualsStepQty() {
        // Arrange
        VotePrice validVotePrice = VotePrice.create(validMoney, 5, 5); // minQty == stepQty

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should not satisfy specification when cap is not divisible by stepQty")
    void shouldNotSatisfySpecificationWhenCapIsNotDivisibleByStepQty() {
        // Arrange
        VotePrice invalidVotePrice = VotePrice.createWithCap(validMoney, 5, 3, 10); // cap % stepQty != 0

        // Act
        boolean result = specification.isSatisfiedBy(invalidVotePrice);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should satisfy specification when cap is divisible by stepQty")
    void shouldSatisfySpecificationWhenCapIsDivisibleByStepQty() {
        // Arrange
        VotePrice validVotePrice = VotePrice.createWithCap(validMoney, 5, 3, 15); // cap % stepQty == 0

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should not satisfy specification when stepQty plus minQty exceeds cap")
    void shouldNotSatisfySpecificationWhenStepQtyPlusMinQtyExceedsCap() {
        // Arrange
        VotePrice invalidVotePrice = VotePrice.createWithCap(validMoney, 8, 4, 10); // stepQty + minQty = 12 > cap = 10

        // Act
        boolean result = specification.isSatisfiedBy(invalidVotePrice);

        // Assert
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("Should satisfy specification when stepQty plus minQty equals cap")
    void shouldSatisfySpecificationWhenStepQtyPlusMinQtyEqualsCap() {
        // Arrange
        VotePrice validVotePrice = VotePrice.createWithCap(validMoney, 5, 5, 10); // stepQty + minQty = 10 == cap = 10

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should satisfy specification when stepQty plus minQty is less than cap")
    void shouldSatisfySpecificationWhenStepQtyPlusMinQtyIsLessThanCap() {
        // Arrange
        VotePrice validVotePrice = VotePrice.createWithCap(validMoney, 3, 2, 10); // stepQty + minQty = 5 < cap = 10

        // Act
        boolean result = specification.isSatisfiedBy(validVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should handle edge case with minimum valid values")
    void shouldHandleEdgeCaseWithMinimumValidValues() {
        // Arrange
        VotePrice edgeCaseVotePrice = VotePrice.createWithCap(validMoney, 1, 1, 2); // All minimum valid values

        // Act
        boolean result = specification.isSatisfiedBy(edgeCaseVotePrice);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should handle multiple business rule violations")
    void shouldHandleMultipleBusinessRuleViolations() {
        // Arrange - This will fail construction due to VotePrice validation
        // So we need to test cases that pass VotePrice validation but fail specification

        // Case 1: minQty < stepQty
        VotePrice violatesMinQtyRule = VotePrice.create(validMoney, 2, 5 );

        // Act & Assert
        assertThat(specification.isSatisfiedBy(violatesMinQtyRule)).isFalse();
    }

    @Test
    @DisplayName("Should be composition-friendly with other specifications")
    void shouldBeCompositionFriendlyWithOtherSpecifications() {
        // Arrange
        VotePrice validVotePrice = VotePrice.create(validMoney, 5, 1);
        VotePrice invalidVotePrice = VotePrice.create(validMoney, 2, 5);

        Specification<VotePrice> alwaysTrue = new Specification<VotePrice>() {
            @Override
            public boolean isSatisfiedBy(VotePrice candidate) {
                return true;
            }
        };

        // Act - Testing composition using and() method from BaseSpecification
        Specification<VotePrice> combined = specification.and(alwaysTrue);

        // Assert
        assertThat(combined.isSatisfiedBy(validVotePrice)).isTrue();
        assertThat(combined.isSatisfiedBy(invalidVotePrice)).isFalse();
    }

    @Test
    @DisplayName("Should handle complex business scenarios")
    void shouldHandleComplexBusinessScenarios() {
        // Scenario 1: High volume voting with specific constraints
        VotePrice highVolumeValid = VotePrice.createWithCap(validMoney, 100, 50, 1000);
        assertThat(specification.isSatisfiedBy(highVolumeValid)).isTrue();

        // Scenario 2: Micro-transaction voting
        VotePrice microTransactionValid = VotePrice.createWithCap(validMoney, 1, 1, 10);
        assertThat(specification.isSatisfiedBy(microTransactionValid)).isTrue();

        // Scenario 3: Invalid business rule combinations
        VotePrice invalidCombination = VotePrice.create(validMoney, 10, 15); // minQty < stepQty
        assertThat(specification.isSatisfiedBy(invalidCombination)).isFalse();
    }

    @Test
    @DisplayName("Should validate cap divisibility edge cases")
    void shouldValidateCapDivisibilityEdgeCases() {
        // Test various cap and stepQty combinations

        // Valid: cap is exact multiple of stepQty
        VotePrice exactMultiple = VotePrice.createWithCap(validMoney, 6, 3, 12); // 12 % 3 = 0
        assertThat(specification.isSatisfiedBy(exactMultiple)).isTrue();

        // Invalid: cap leaves remainder when divided by stepQty
        VotePrice withRemainder = VotePrice.createWithCap(validMoney, 5, 3, 11); // 11 % 3 = 2
        assertThat(specification.isSatisfiedBy(withRemainder)).isFalse();

        // Valid: stepQty of 1 (always divisible)
        VotePrice stepOfOne = VotePrice.createWithCap(validMoney, 1, 1, 100);
        assertThat(specification.isSatisfiedBy(stepOfOne)).isTrue();
    }

    @Test
    @DisplayName("Should handle null candidate gracefully")
    void shouldHandleNullCandidateGracefully() {
        // Act & Assert
        assertThatThrownBy(() -> specification.isSatisfiedBy(null))
                .isInstanceOf(NullPointerException.class);
    }
}