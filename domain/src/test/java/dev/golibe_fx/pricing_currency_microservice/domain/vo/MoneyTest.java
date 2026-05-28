package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import dev.golibe_fx.pricing_currency_microservice.domain.exception.CurrencyNotAllowedException;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive test suite for Money value object.
 *
 * Tests the Money value object following DDD principles with focus on
 * immutability, validation, and business rule enforcement through
 * domain specifications as outlined in CLAUDE.md.
 *
 * @see Money
 * @see CurrencyAllowedSpecification
 */

@DisplayName("Money Value Object Tests")
public class MoneyTest {


    private final  CurrencyAllowedSpecification currencyAllowedSpec = new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.NGN, DomainCurrency.USD) );

    private static final DomainCurrency VALID_DOMAIN_CURRENCY = DomainCurrency.GBP;
    private static final Long VALID_VALUE = 100L;
    private static final Long ZERO_VALUE = 0L;
    private static final Long NEGATIVE_VALUE = -50L;



    @Test
    @DisplayName("Should create Money with valid currency and positive value")
    void shouldCreateMoneyWithValidCurrencyAndPositiveValue() {
        // Arrange & Act
        Money money = Money.of(VALID_DOMAIN_CURRENCY, VALID_VALUE, currencyAllowedSpec);

        // Assert
        assertThat(money.getCurrency()).isEqualTo(VALID_DOMAIN_CURRENCY);
        assertThat(money.getValue()).isEqualTo(BigDecimal.valueOf(VALID_VALUE));
        assertThat(currencyAllowedSpec.isSatisfiedBy(VALID_DOMAIN_CURRENCY)).isTrue();
    }

    @Test
    @DisplayName("Should create Money with zero value")
    void shouldCreateMoneyWithZeroValue() {
        // Arrange & Act
        Money money = Money.of(VALID_DOMAIN_CURRENCY, ZERO_VALUE, currencyAllowedSpec);

        // Assert
        assertThat(money.getCurrency()).isEqualTo(VALID_DOMAIN_CURRENCY);
        assertThat(money.getValue()).isEqualTo(BigDecimal.valueOf(ZERO_VALUE));
    }

    @Test
    @DisplayName("Should create Money with all supported currencies")
    void shouldCreateMoneyWithAllSupportedCurrencies() {
        // Arrange
        DomainCurrency[] supportedCurrencies = {DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN};

        // Act & Assert
        for (DomainCurrency domainCurrency : supportedCurrencies) {
            Money money = Money.of(domainCurrency, VALID_VALUE, currencyAllowedSpec);
            assertThat(money.getCurrency()).isEqualTo(domainCurrency);
            assertThat(money.getValue()).isEqualTo(BigDecimal.valueOf(VALID_VALUE));
        }

    }

    @Test
    @DisplayName("Should throw CurrencyNotAllowedException when currency not allowed")
    void shouldThrowCurrencyNotAllowedExceptionWhenCurrencyNotAllowed() {
        // Arrange

        assertThat(currencyAllowedSpec.isSatisfiedBy(DomainCurrency.CAD)).isFalse();

        // Act & Assert
        assertThatThrownBy(() -> Money.of(DomainCurrency.CAD, VALID_VALUE, currencyAllowedSpec))
                .isInstanceOf(CurrencyNotAllowedException.class)
                .hasMessageContaining("This currency did not meet the our currencies allowed specifications")
                .hasMessageContaining("please change to an acceptable currency");


    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when value is negative")
    void shouldThrowIllegalArgumentExceptionWhenValueIsNegative() {
        // Act & Assert
        assertThatThrownBy(() -> Money.of(VALID_DOMAIN_CURRENCY, NEGATIVE_VALUE, currencyAllowedSpec))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Incorrect number entry value of money must be larger or equal to zero");


    }

    @Test
    @DisplayName("Should validate currency before checking value")
    void shouldValidateCurrencyBeforeCheckingValue() {
        // Arrange
        assertThat(currencyAllowedSpec.isSatisfiedBy(DomainCurrency.CAD)).isFalse();

        // Act & Assert
        assertThatThrownBy(() -> Money.of(DomainCurrency.CAD, NEGATIVE_VALUE, currencyAllowedSpec))
                .isInstanceOf(CurrencyNotAllowedException.class);


    }

    @Test
    @DisplayName("Should throw CurrencyNotAllowedException when currency is null")
    void shouldThrowCurrencyNotAllowedExceptionWhenCurrencyIsNull() {
        // Act & Assert — spec check fires before null check, so CurrencyNotAllowedException is thrown
        assertThatThrownBy(() -> Money.of(null, VALID_VALUE, currencyAllowedSpec))
                .isInstanceOf(CurrencyNotAllowedException.class);
    }

    @Test
    @DisplayName("Should throw NullPointerException when value is null")
    void shouldThrowNullPointerExceptionWhenValueIsNull() {
        // Act & Assert
        assertThatThrownBy(() -> Money.of(VALID_DOMAIN_CURRENCY, (BigDecimal) null, currencyAllowedSpec))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Should throw NullPointerException when currency specification is null")
    void shouldThrowNullPointerExceptionWhenCurrencySpecificationIsNull() {
        // Act & Assert
        assertThatThrownBy(() -> Money.of(VALID_DOMAIN_CURRENCY, VALID_VALUE, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("Money should be immutable")
    void moneyShouldBeImmutable() {
        // Arrange
        Money money = Money.of(VALID_DOMAIN_CURRENCY, VALID_VALUE, currencyAllowedSpec);

        // Act & Assert - No setters should exist (compile-time check)
        assertThat(money.getCurrency()).isEqualTo(VALID_DOMAIN_CURRENCY);
        assertThat(money.getValue()).isEqualTo(BigDecimal.valueOf(VALID_VALUE));

        // Verify getters return the same values consistently
        assertThat(money.getCurrency()).isEqualTo(VALID_DOMAIN_CURRENCY);
        assertThat(money.getValue()).isEqualTo(BigDecimal.valueOf(VALID_VALUE));
    }

    @Test
    @DisplayName("Should handle edge case values")
    void shouldHandleEdgeCaseValues() {
        // Arrange
        Long maxValue = Long.MAX_VALUE;
        Long minValidValue = 0L;

        // Act & Assert
        Money maxMoney = Money.of(VALID_DOMAIN_CURRENCY, maxValue, currencyAllowedSpec);
        Money minMoney = Money.of(VALID_DOMAIN_CURRENCY, minValidValue, currencyAllowedSpec);

        assertThat(maxMoney.getValue()).isEqualTo(BigDecimal.valueOf(maxValue));
        assertThat(minMoney.getValue()).isEqualTo(BigDecimal.valueOf(minValidValue));
    }


}