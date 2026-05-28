package dev.golibe_fx.pricing_currency_microservice.domain.specification;

import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Comprehensive test suite for CurrencyAllowedSpecification.
 *
 * Tests the CurrencyAllowedSpecification following DDD principles with focus on
 * business rule validation and specification pattern behavior
 *
 * @see CurrencyAllowedSpecification
 * @see DomainCurrency
 */
@DisplayName("CurrencyAllowedSpecification Tests")
public class DomainCurrencyAllowedSpecificationTest {

    @Test
    @DisplayName("Should satisfy specification when currency is in allowed list")
    void shouldSatisfySpecificationWhenCurrencyIsInAllowedList() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
    }

    @Test
    @DisplayName("Should not satisfy specification when currency is not in allowed list")
    void shouldNotSatisfySpecificationWhenCurrencyIsNotInAllowedList() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
    }

    @Test
    @DisplayName("Should not satisfy specification when allowed list is empty")
    void shouldNotSatisfySpecificationWhenAllowedListIsEmpty() {
        // Arrange
        List<DomainCurrency> emptyList = Collections.emptyList();
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(emptyList);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isFalse();
        assertThat(specification.isSatisfiedBy(DomainCurrency.USD)).isFalse();
        assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
    }

    @Test
    @DisplayName("Should handle null allowed currencies list gracefully")
    void shouldHandleNullAllowedCurrenciesListGracefully() {
        // Arrange
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(null);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isFalse();
        assertThat(specification.isSatisfiedBy(DomainCurrency.USD)).isFalse();
        assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
    }

    @Test
    @DisplayName("Should satisfy specification with single allowed currency")
    void shouldSatisfySpecificationWithSingleAllowedCurrency() {
        // Arrange
        List<DomainCurrency> singleDomainCurrency = Collections.singletonList(DomainCurrency.GBP);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(singleDomainCurrency);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
        assertThat(specification.isSatisfiedBy(DomainCurrency.USD)).isFalse();
        assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
    }

    @Test
    @DisplayName("Should handle all available currencies")
    void shouldHandleAllAvailableCurrencies() {
        // Arrange
        List<DomainCurrency> allCurrencies = Arrays.asList(DomainCurrency.values());
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allCurrencies);

        // Act & Assert
        for (DomainCurrency domainCurrency : DomainCurrency.values()) {
            assertThat(specification.isSatisfiedBy(domainCurrency)).isTrue();
        }
    }

    @Test
    @DisplayName("Should be case sensitive for currency enum values")
    void shouldBeCaseSensitiveForCurrencyEnumValues() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
        // Note: Since we're using enum, case sensitivity is automatically handled by Java
        // This test documents the expected behavior
    }

    @Test
    @DisplayName("Should support duplicate currencies in allowed list")
    void shouldSupportDuplicateCurrenciesInAllowedList() {
        // Arrange
        List<DomainCurrency> allowedWithDuplicates = Arrays.asList(DomainCurrency.GBP, DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedWithDuplicates);

        // Act & Assert
        assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
        assertThat(specification.isSatisfiedBy(DomainCurrency.USD)).isTrue();
        assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
    }

    @Test
    @DisplayName("Should be composition-friendly with other specifications")
    void shouldBeCompositionFriendlyWithOtherSpecifications() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification currencySpec = new CurrencyAllowedSpecification(allowedCurrencies);

        Specification<DomainCurrency> alwaysTrue = new Specification<DomainCurrency>() {
            @Override
            public boolean isSatisfiedBy(DomainCurrency candidate) {
                return true;
            }
        };

        Specification<DomainCurrency> alwaysFalse = new Specification<DomainCurrency>() {
            @Override
            public boolean isSatisfiedBy(DomainCurrency candidate) {
                return false;
            }
        };

        // Act - Testing composition using and() method from BaseSpecification
        Specification<DomainCurrency> andTrue = currencySpec.and(alwaysTrue);
        Specification<DomainCurrency> andFalse = currencySpec.and(alwaysFalse);

        // Assert
        assertThat(andTrue.isSatisfiedBy(DomainCurrency.GBP)).isTrue(); // true AND true = true
        assertThat(andTrue.isSatisfiedBy(DomainCurrency.NGN)).isFalse(); // false AND true = false
        assertThat(andFalse.isSatisfiedBy(DomainCurrency.GBP)).isFalse(); // true AND false = false
        assertThat(andFalse.isSatisfiedBy(DomainCurrency.NGN)).isFalse(); // false AND false = false
    }

    @Test
    @DisplayName("Should support OR composition with other specifications")
    void shouldSupportOrCompositionWithOtherSpecifications() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP);
        CurrencyAllowedSpecification currencySpec = new CurrencyAllowedSpecification(allowedCurrencies);

        Specification<DomainCurrency> alwaysTrue = new Specification<DomainCurrency>() {
            @Override
            public boolean isSatisfiedBy(DomainCurrency candidate) {
                return true;
            }
        };

        // Act - Testing composition using or() method from BaseSpecification
        Specification<DomainCurrency> orTrue = currencySpec.or(alwaysTrue);

        // Assert
        assertThat(orTrue.isSatisfiedBy(DomainCurrency.GBP)).isTrue(); // true OR true = true
        assertThat(orTrue.isSatisfiedBy(DomainCurrency.NGN)).isTrue(); // false OR true = true
    }

    @Test
    @DisplayName("Should support NOT composition")
    void shouldSupportNotComposition() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification currencySpec = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act - Testing composition using not() method from BaseSpecification
        Specification<DomainCurrency> notSpec = currencySpec.not();

        // Assert
        assertThat(notSpec.isSatisfiedBy(DomainCurrency.GBP)).isFalse(); // NOT true = false
        assertThat(notSpec.isSatisfiedBy(DomainCurrency.USD)).isFalse(); // NOT true = false
        assertThat(notSpec.isSatisfiedBy(DomainCurrency.NGN)).isTrue(); // NOT false = true
    }

    @Test
    @DisplayName("Should handle complex business scenarios")
    void shouldHandleComplexBusinessScenarios() {
        // Scenario 1: UK and US markets only
        List<DomainCurrency> ukUsMarkets = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification ukUsSpec = new CurrencyAllowedSpecification(ukUsMarkets);

        assertThat(ukUsSpec.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
        assertThat(ukUsSpec.isSatisfiedBy(DomainCurrency.USD)).isTrue();
        assertThat(ukUsSpec.isSatisfiedBy(DomainCurrency.NGN)).isFalse();

        // Scenario 2: Nigerian markets only
        List<DomainCurrency> nigerianMarkets = Arrays.asList(DomainCurrency.NGN);
        CurrencyAllowedSpecification nigerianSpec = new CurrencyAllowedSpecification(nigerianMarkets);

        assertThat(nigerianSpec.isSatisfiedBy(DomainCurrency.NGN)).isTrue();
        assertThat(nigerianSpec.isSatisfiedBy(DomainCurrency.GBP)).isFalse();
        assertThat(nigerianSpec.isSatisfiedBy(DomainCurrency.USD)).isFalse();

        // Scenario 3: Global markets (all currencies)
        List<DomainCurrency> globalMarkets = Arrays.asList(DomainCurrency.values());
        CurrencyAllowedSpecification globalSpec = new CurrencyAllowedSpecification(globalMarkets);

        for (DomainCurrency domainCurrency : DomainCurrency.values()) {
            assertThat(globalSpec.isSatisfiedBy(domainCurrency)).isTrue();
        }
    }

    @Test
    @DisplayName("Should maintain consistent behavior across multiple calls")
    void shouldMaintainConsistentBehaviorAcrossMultipleCalls() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act & Assert - Multiple calls should return consistent results
        for (int count  = 0; count <= 10; count++) {
            assertThat(specification.isSatisfiedBy(DomainCurrency.GBP)).isTrue();
            assertThat(specification.isSatisfiedBy(DomainCurrency.USD)).isTrue();
            assertThat(specification.isSatisfiedBy(DomainCurrency.NGN)).isFalse();
        }
    }

    @Test
    @DisplayName("Should handle null candidate currency")
    void shouldHandleNullCandidateCurrency() {
        // Arrange
        List<DomainCurrency> allowedCurrencies = Arrays.asList(DomainCurrency.GBP, DomainCurrency.USD);
        CurrencyAllowedSpecification specification = new CurrencyAllowedSpecification(allowedCurrencies);

        // Act & Assert
        // The current implementation uses contains() which returns false for null
        // This test documents the current behavior
        assertThat(specification.isSatisfiedBy(null)).isFalse();
    }
}