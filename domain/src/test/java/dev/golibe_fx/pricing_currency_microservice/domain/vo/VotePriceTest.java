package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive test suite for VotePrice value object.
 *
 * Tests the VotePrice value object following DDD principles with focus on
 * immutability, validation, business rule enforcement, and factory methods
 * as outlined in CLAUDE.md.
 *
 * @see VotePrice
 * @see Money
 */
@DisplayName("VotePrice Value Object Tests")
public class VotePriceTest {

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));

    private Money validPrice;
    private static final int VALID_MIN_QTY = 5;
    private static final int VALID_STEP_QTY = 1;
    private static final int VALID_CAP = 100;

    @BeforeEach
    void setUp() {
        validPrice = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);
    }

    @Test
    @DisplayName("Should create VotePrice with valid parameters")
    void shouldCreateVotePriceWithValidParameters() {
        // Act
        VotePrice votePrice =  VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);

        // Assert
        assertThat(votePrice.getPrice().getValue()).isEqualTo(validPrice.getValue());
        assertThat(votePrice.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(votePrice.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(votePrice.getCap()).isPresent().contains(VALID_CAP);
    }

    @Test
    @DisplayName("Should create VotePrice without cap")
    void shouldCreateVotePriceWithoutCap() {
        // Act
        VotePrice votePrice = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);

        // Assert
        assertThat(votePrice.getPrice()).isEqualTo(validPrice);
        assertThat(votePrice.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(votePrice.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(votePrice.getCap()).isEmpty();
    }

    @Test
    @DisplayName("Should create VotePrice using factory method without cap")
    void shouldCreateVotePriceUsingFactoryMethodWithoutCap() {
        // Act
        VotePrice votePrice = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);

        // Assert
        assertThat(votePrice.getPrice()).isEqualTo(validPrice);
        assertThat(votePrice.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(votePrice.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(votePrice.getCap()).isEmpty();
    }

    @Test
    @DisplayName("Should create VotePrice using factory method with cap")
    void shouldCreateVotePriceUsingFactoryMethodWithCap() {
        // Act
        VotePrice votePrice = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);

        // Assert
        assertThat(votePrice.getPrice()).isEqualTo(validPrice);
        assertThat(votePrice.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(votePrice.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(votePrice.getCap()).isPresent().contains(VALID_CAP);
    }

    @Test
    @DisplayName("Should throw NullPointerException when price is null")
    void shouldThrowNullPointerExceptionWhenPriceIsNull() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(null, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("price");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when minQty is zero")
    void shouldThrowIllegalArgumentExceptionWhenMinQtyIsZero() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(validPrice, 0, VALID_STEP_QTY, VALID_CAP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minQty must be positive");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when minQty is negative")
    void shouldThrowIllegalArgumentExceptionWhenMinQtyIsNegative() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(validPrice, -1, VALID_STEP_QTY, VALID_CAP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minQty must be positive");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when stepQty is zero")
    void shouldThrowIllegalArgumentExceptionWhenStepQtyIsZero() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(validPrice, VALID_MIN_QTY, 0, VALID_CAP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stepQty must be positive");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when stepQty is negative")
    void shouldThrowIllegalArgumentExceptionWhenStepQtyIsNegative() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(validPrice, VALID_MIN_QTY, -1, VALID_CAP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stepQty must be positive");
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when cap is less than minQty")
    void shouldThrowIllegalArgumentExceptionWhenCapIsLessThanMinQty() {
        // Act & Assert
        assertThatThrownBy(() -> VotePrice.createWithCap(validPrice, 10, VALID_STEP_QTY, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cap must be greater than or equal to minQty");
    }

    @Test
    @DisplayName("Should accept cap equal to minQty")
    void shouldAcceptCapEqualToMinQty() {
        // Act
        VotePrice votePrice = VotePrice.createWithCap(validPrice, 10, VALID_STEP_QTY, 10);

        // Assert
        assertThat(votePrice.getCap()).isPresent().contains(10);
        assertThat(votePrice.getMinQty()).isEqualTo(10);
    }

    @Test
    @DisplayName("Should handle null cap parameter gracefully")
    void shouldHandleNullCapParameterGracefully() {
        // Act
        VotePrice votePrice = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, null);

        // Assert
        assertThat(votePrice.getCap()).isEmpty();
    }

    @Test
    @DisplayName("Should create new instance with updated price")
    void shouldCreateNewInstanceWithUpdatedPrice() {
        // Arrange
        VotePrice original = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);
        Money newPrice = Money.of(DomainCurrency.USD, 2000L, currencyAllowedSpec);

        // Act
        VotePrice updated = original.withPrice(newPrice);

        // Assert
        assertThat(updated.getPrice()).isEqualTo(newPrice);
        assertThat(updated.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(updated.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(updated.getCap()).isEmpty();

        // Verify original is unchanged (immutability)
        assertThat(original.getPrice()).isEqualTo(validPrice);
    }

    @Test
    @DisplayName("Should create new instance with updated minQty")
    void shouldCreateNewInstanceWithUpdatedMinQty() {
        // Arrange
        VotePrice original = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);
        int newMinQty = 10;

        // Act
        VotePrice updated = original.withMinQty(newMinQty);

        // Assert
        assertThat(updated.getMinQty()).isEqualTo(newMinQty);
        assertThat(updated.getPrice()).isEqualTo(validPrice);
        assertThat(updated.getStepQty()).isEqualTo(VALID_STEP_QTY);
        assertThat(updated.getCap()).isEmpty();

        // Verify original is unchanged (immutability)
        assertThat(original.getMinQty()).isEqualTo(VALID_MIN_QTY);
    }

    @Test
    @DisplayName("Should create new instance with updated stepQty")
    void shouldCreateNewInstanceWithUpdatedStepQty() {
        // Arrange
        VotePrice original = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);
        int newStepQty = 5;

        // Act
        VotePrice updated = original.withStepQty(newStepQty);

        // Assert
        assertThat(updated.getStepQty()).isEqualTo(newStepQty);
        assertThat(updated.getPrice()).isEqualTo(validPrice);
        assertThat(updated.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(updated.getCap()).isEmpty();

        // Verify original is unchanged (immutability)
        assertThat(original.getStepQty()).isEqualTo(VALID_STEP_QTY);
    }

    @Test
    @DisplayName("Should create new instance with cap added")
    void shouldCreateNewInstanceWithCapAdded() {
        // Arrange
        VotePrice original = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);
        int newCap = 50;

        // Act
        VotePrice updated = original.withCap(newCap);

        // Assert
        assertThat(updated.getCap()).isPresent().contains(newCap);
        assertThat(updated.getPrice()).isEqualTo(validPrice);
        assertThat(updated.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(updated.getStepQty()).isEqualTo(VALID_STEP_QTY);

        // Verify original is unchanged (immutability)
        assertThat(original.getCap()).isEmpty();
    }

    @Test
    @DisplayName("Should create new instance with cap removed")
    void shouldCreateNewInstanceWithCapRemoved() {
        // Arrange
        VotePrice original = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);

        // Act
        VotePrice updated = original.withoutCap();

        // Assert
        assertThat(updated.getCap()).isEmpty();
        assertThat(updated.getPrice()).isEqualTo(validPrice);
        assertThat(updated.getMinQty()).isEqualTo(VALID_MIN_QTY);
        assertThat(updated.getStepQty()).isEqualTo(VALID_STEP_QTY);

        // Verify original is unchanged (immutability)
        assertThat(original.getCap()).isPresent().contains(VALID_CAP);
    }

    @Test
    @DisplayName("Should implement equals correctly")
    void shouldImplementEqualsCorrectly() {
        // Arrange
        VotePrice votePrice1 = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);
        VotePrice votePrice2 = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);
        VotePrice votePrice3 = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, 50);

        // Act & Assert
        assertThat(votePrice1).isEqualTo(votePrice2);
        assertThat(votePrice1).isNotEqualTo(votePrice3);
        assertThat(votePrice1).isEqualTo(votePrice1);
        assertThat(votePrice1).isNotEqualTo(null);
        assertThat(votePrice1).isNotEqualTo(new Object());
    }

    @Test
    @DisplayName("Should implement hashCode correctly")
    void shouldImplementHashCodeCorrectly() {
        // Arrange
        VotePrice votePrice1 = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);
        VotePrice votePrice2 = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);

        // Act & Assert
        assertThat(votePrice1.hashCode()).isEqualTo(votePrice2.hashCode());
    }

    @Test
    @DisplayName("Should implement toString correctly")
    void shouldImplementToStringCorrectly() {
        // Arrange
        VotePrice votePrice = VotePrice.createWithCap(validPrice, VALID_MIN_QTY, VALID_STEP_QTY, VALID_CAP);

        // Act
        String toString = votePrice.toString();

        // Assert
        assertThat(toString)
                .contains("VotePrice{")
                .contains("price=" + validPrice)
                .contains("minQty=" + VALID_MIN_QTY)
                .contains("stepQty=" + VALID_STEP_QTY)
                .contains("cap=Optional[" + VALID_CAP + "]");
    }

    @Test
    @DisplayName("Should validate business rules in with methods")
    void shouldValidateBusinessRulesInWithMethods() {
        // Arrange
        VotePrice original = VotePrice.create(validPrice, VALID_MIN_QTY, VALID_STEP_QTY);

        // Act & Assert - Testing validation in with methods
        assertThatThrownBy(() -> original.withMinQty(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minQty must be positive");

        assertThatThrownBy(() -> original.withStepQty(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stepQty must be positive");

        assertThatThrownBy(() -> original.withCap(2)) // Less than VALID_MIN_QTY (5)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Cap must be greater than or equal to minQty");
    }
}