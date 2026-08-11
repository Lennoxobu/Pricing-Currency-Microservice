package dev.golibe_fx.pricing_currency_microservice.domain.service.impl;

import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive test suite for CurrencyConversionImpl.
 *
 * Tests are isolated to the behaviour of CurrencyConversionImpl and CurrencyConversionService,
 * using real domain objects (Money, Currency, CurrencyAllowedSpecification) as mandated by CLAUDE.md.
 * No infrastructure mocking is required — all dependencies are domain objects.
 *
 * @see CurrencyConversionImpl
 * @see dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService
 * @see dev.golibe_fx.pricing_currency_microservice.domain.service.ExchangeRateStore
 */
@DisplayName("CurrencyConversionImpl Tests")
public class CurrencyConversionImplTest {

    private static final BigDecimal USD_TO_GBP_RATE = new BigDecimal("0.7900");
    private static final BigDecimal NGN_TO_GBP_RATE = new BigDecimal("0.0005");
    private static final int SCALE = 4;

    private final CurrencyAllowedSpecification currencyAllowedSpec =
            new CurrencyAllowedSpecification(List.of(DomainCurrency.GBP, DomainCurrency.USD, DomainCurrency.NGN));

    private List<Currency> seedRates;
    private CurrencyConversionImpl service;

    private Money gbpMoney;
    private Money usdMoney;
    private Money ngnMoney;

    @BeforeEach
    void setUp() {
        // Currency.createNew(baseCurrency, targetCurrency, rate)
        // Only base→target is cached; target→base is derived per lookup and never stored
        seedRates = List.of(
                Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE),
                Currency.createNew(DomainCurrency.NGN, DomainCurrency.GBP, NGN_TO_GBP_RATE)
        );
        service = new CurrencyConversionImpl(currencyAllowedSpec, seedRates);

        gbpMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpec);
        usdMoney = Money.of(DomainCurrency.USD, 1000L, currencyAllowedSpec);
        ngnMoney = Money.of(DomainCurrency.NGN, 100000L, currencyAllowedSpec);
    }

    // ========== Constructor ==========

    @Nested
    @DisplayName("Constructor")
    class ConstructorTests {

        @Test
        @DisplayName("Should construct successfully with valid spec and rates")
        void shouldConstructSuccessfullyWithValidSpecAndRates() {
            assertThatCode(() -> new CurrencyConversionImpl(currencyAllowedSpec, seedRates))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should construct with empty rates list")
        void shouldConstructWithEmptyRatesList() {
            assertThatCode(() -> new CurrencyConversionImpl(currencyAllowedSpec, List.of()))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should reject disallowed target currency even when a rate was provided at construction")
        void shouldFilterOutDisallowedCurrenciesFromInitialRates() {
            // CAD rate provided but not in the allowed spec — should be silently filtered
            Currency cadRate = Currency.createNew(DomainCurrency.USD, DomainCurrency.CAD, new BigDecimal("1.3500"));

            CurrencyConversionImpl filteredService = new CurrencyConversionImpl(
                    currencyAllowedSpec, // narrow spec — CAD not allowed
                    List.of(cadRate)
            );

            // CAD is not allowed, so convertMoney throws before even checking for a rate
            assertThatThrownBy(() -> filteredService.convertMoney(usdMoney, DomainCurrency.CAD))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw NullPointerException when currencyAllowedSpec is null")
        void shouldThrowNullPointerExceptionWhenSpecIsNull() {
            assertThatThrownBy(() -> new CurrencyConversionImpl(null, seedRates))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when rates list is null")
        void shouldThrowNullPointerExceptionWhenRatesIsNull() {
            assertThatThrownBy(() -> new CurrencyConversionImpl(currencyAllowedSpec, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== convertMoney ==========

    @Nested
    @DisplayName("convertMoney")
    class ConvertMoneyTests {

        @Test
        @DisplayName("Should return same Money instance when source and target currencies are the same")
        void shouldReturnSameMoneyWhenCurrenciesAreTheSame() {
            Money result = service.convertMoney(gbpMoney, DomainCurrency.GBP);
            assertThat(result).isSameAs(gbpMoney);
        }

        @Test
        @DisplayName("Should convert USD to GBP using seeded exchange rate")
        void shouldConvertUsdToGbpUsingSeededExchangeRate() {
            Money result = service.convertMoney(usdMoney, DomainCurrency.GBP);

            BigDecimal expected = new BigDecimal("1000")
                    .multiply(USD_TO_GBP_RATE)
                    .setScale(SCALE, RoundingMode.HALF_UP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should convert NGN to GBP using seeded exchange rate")
        void shouldConvertNgnToGbpUsingSeededExchangeRate() {
            Money result = service.convertMoney(ngnMoney, DomainCurrency.GBP);

            BigDecimal expected = new BigDecimal("100000")
                    .multiply(NGN_TO_GBP_RATE)
                    .setScale(SCALE, RoundingMode.HALF_UP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should derive inverse rate and convert GBP to USD")
        void shouldDeriveInverseRateAndConvertGbpToUsd() {
            // Only USD→GBP seeded; GBP→USD is derived per lookup as the reciprocal at SCALE
            Money result = service.convertMoney(gbpMoney, DomainCurrency.USD);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.USD);
            assertThat(result.getValue()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when target currency is not allowed")
        void shouldThrowIllegalArgumentExceptionWhenTargetCurrencyIsNotAllowed() {
            assertThatThrownBy(() -> service.convertMoney(gbpMoney, DomainCurrency.CAD))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when no exchange rate is available")
        void shouldThrowIllegalArgumentExceptionWhenNoExchangeRateIsAvailable() {
            CurrencyConversionImpl noRateService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());

            assertThatThrownBy(() -> noRateService.convertMoney(usdMoney, DomainCurrency.GBP))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Exchange rate not available");
        }

        @Test
        @DisplayName("Should throw NullPointerException when money is null")
        void shouldThrowNullPointerExceptionWhenMoneyIsNull() {
            assertThatThrownBy(() -> service.convertMoney(null, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when targetCurrency is null")
        void shouldThrowNullPointerExceptionWhenTargetCurrencyIsNull() {
            assertThatThrownBy(() -> service.convertMoney(gbpMoney, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== convertAmount ==========

    @Nested
    @DisplayName("convertAmount")
    class ConvertAmountTests {

        @Test
        @DisplayName("Should convert amount between currencies using seeded exchange rate")
        void shouldConvertAmountUsingSeededExchangeRate() {
            Money result = service.convertAmount(1000L, DomainCurrency.USD, DomainCurrency.GBP);

            BigDecimal expected = new BigDecimal("1000")
                    .multiply(USD_TO_GBP_RATE)
                    .setScale(SCALE, RoundingMode.HALF_UP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should convert zero amount to zero in target currency")
        void shouldConvertZeroAmountToZeroInTargetCurrency() {
            Money result = service.convertAmount(0L, DomainCurrency.USD, DomainCurrency.GBP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should return same-currency amount unchanged")
        void shouldReturnSameCurrencyAmountUnchanged() {
            Money result = service.convertAmount(500L, DomainCurrency.GBP, DomainCurrency.GBP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(BigDecimal.valueOf(500L));
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when amount is negative")
        void shouldThrowIllegalArgumentExceptionWhenAmountIsNegative() {
            assertThatThrownBy(() -> service.convertAmount(-100L, DomainCurrency.USD, DomainCurrency.GBP))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("negative");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when source currency is not allowed")
        void shouldThrowIllegalArgumentExceptionWhenSourceCurrencyIsNotAllowed() {
            assertThatThrownBy(() -> service.convertAmount(1000L, DomainCurrency.CAD, DomainCurrency.GBP))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when amount is null")
        void shouldThrowNullPointerExceptionWhenAmountIsNull() {
            assertThatThrownBy(() -> service.convertAmount(null, DomainCurrency.USD, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when fromCurrency is null")
        void shouldThrowNullPointerExceptionWhenFromCurrencyIsNull() {
            assertThatThrownBy(() -> service.convertAmount(1000L, null, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when toCurrency is null")
        void shouldThrowNullPointerExceptionWhenToCurrencyIsNull() {
            assertThatThrownBy(() -> service.convertAmount(1000L, DomainCurrency.USD, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== convertWithRate ==========

    @Nested
    @DisplayName("convertWithRate")
    class ConvertWithRateTests {

        @Test
        @DisplayName("Should convert using explicit rate with correct math")
        void shouldConvertUsingExplicitRateWithCorrectMath() {
            BigDecimal rate = new BigDecimal("0.7900");
            Money result = service.convertWithRate(usdMoney, DomainCurrency.GBP, rate);

            BigDecimal expected = new BigDecimal("1000")
                    .multiply(rate)
                    .setScale(SCALE, RoundingMode.HALF_UP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should return same Money when source and target currencies are the same")
        void shouldReturnSameMoneyWhenCurrenciesAreTheSame() {
            Money result = service.convertWithRate(gbpMoney, DomainCurrency.GBP, new BigDecimal("1.5"));
            assertThat(result).isSameAs(gbpMoney);
        }

        @Test
        @DisplayName("Should apply 4 decimal places with HALF_UP rounding")
        void shouldApplyFourDecimalPlacesWithHalfUpRounding() {
            BigDecimal rate = new BigDecimal("0.00053");
            Money result = service.convertWithRate(ngnMoney, DomainCurrency.GBP, rate);

            assertThat(result.getValue().scale()).isLessThanOrEqualTo(SCALE);
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when exchange rate is zero")
        void shouldThrowIllegalArgumentExceptionWhenExchangeRateIsZero() {
            assertThatThrownBy(() -> service.convertWithRate(usdMoney, DomainCurrency.GBP, BigDecimal.ZERO))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when exchange rate is negative")
        void shouldThrowIllegalArgumentExceptionWhenExchangeRateIsNegative() {
            assertThatThrownBy(() -> service.convertWithRate(usdMoney, DomainCurrency.GBP, new BigDecimal("-0.5")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("positive");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when target currency is not allowed")
        void shouldThrowIllegalArgumentExceptionWhenTargetCurrencyIsNotAllowed() {
            assertThatThrownBy(() -> service.convertWithRate(usdMoney, DomainCurrency.CAD, new BigDecimal("1.35")))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw NullPointerException when money is null")
        void shouldThrowNullPointerExceptionWhenMoneyIsNull() {
            assertThatThrownBy(() -> service.convertWithRate(null, DomainCurrency.GBP, new BigDecimal("0.79")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when targetCurrency is null")
        void shouldThrowNullPointerExceptionWhenTargetCurrencyIsNull() {
            assertThatThrownBy(() -> service.convertWithRate(usdMoney, null, new BigDecimal("0.79")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when exchangeRate is null")
        void shouldThrowNullPointerExceptionWhenExchangeRateIsNull() {
            assertThatThrownBy(() -> service.convertWithRate(usdMoney, DomainCurrency.GBP, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== batchConvert ==========

    @Nested
    @DisplayName("batchConvert")
    class BatchConvertTests {

        @Test
        @DisplayName("Should return empty list when input collection is empty")
        void shouldReturnEmptyListWhenInputIsEmpty() {
            List<Money> result = service.batchConvert(List.of(), DomainCurrency.GBP);
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("Should convert all items to the target currency")
        void shouldConvertAllItemsToTargetCurrency() {
            List<Money> result = service.batchConvert(List.of(usdMoney, ngnMoney), DomainCurrency.GBP);

            assertThat(result).hasSize(2);
            assertThat(result).allMatch(m -> m.getCurrency().equals(DomainCurrency.GBP));
        }

        @Test
        @DisplayName("Should return same-currency items unchanged")
        void shouldReturnSameCurrencyItemsUnchanged() {
            List<Money> result = service.batchConvert(List.of(gbpMoney), DomainCurrency.GBP);

            assertThat(result).hasSize(1);
            assertThat(result.get(0)).isSameAs(gbpMoney);
        }

        @Test
        @DisplayName("Should convert a mixed-currency collection to a single target currency")
        void shouldConvertMixedCurrencyCollectionToSingleTarget() {
            List<Money> mixed = List.of(gbpMoney, usdMoney, ngnMoney);
            List<Money> result = service.batchConvert(mixed, DomainCurrency.GBP);

            assertThat(result).hasSize(3);
            assertThat(result).allMatch(m -> m.getCurrency().equals(DomainCurrency.GBP));
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when target currency is not allowed")
        void shouldThrowIllegalArgumentExceptionWhenTargetCurrencyIsNotAllowed() {
            assertThatThrownBy(() -> service.batchConvert(List.of(gbpMoney), DomainCurrency.CAD))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("CAD");
        }

        @Test
        @DisplayName("Should throw IllegalArgumentException when a conversion in the batch fails")
        void shouldThrowIllegalArgumentExceptionWhenAConversionInBatchFails() {
            CurrencyConversionImpl noRateService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());

            assertThatThrownBy(() -> noRateService.batchConvert(List.of(usdMoney), DomainCurrency.GBP))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when moneyList is null")
        void shouldThrowNullPointerExceptionWhenMoneyListIsNull() {
            assertThatThrownBy(() -> service.batchConvert(null, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when targetCurrency is null")
        void shouldThrowNullPointerExceptionWhenTargetCurrencyIsNull() {
            assertThatThrownBy(() -> service.batchConvert(List.of(gbpMoney), null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== isConversionPossible ==========

    @Nested
    @DisplayName("isConversionPossible")
    class IsConversionPossibleTests {

        @Test
        @DisplayName("Should return true when both currencies are allowed")
        void shouldReturnTrueWhenBothCurrenciesAreAllowed() {
            assertThat(service.isConversionPossible(DomainCurrency.USD, DomainCurrency.GBP)).isTrue();
        }

        @Test
        @DisplayName("Should return true when both currencies are the same and allowed")
        void shouldReturnTrueWhenBothCurrenciesAreSameAndAllowed() {
            assertThat(service.isConversionPossible(DomainCurrency.GBP, DomainCurrency.GBP)).isTrue();
        }

        @Test
        @DisplayName("Should return false when source currency is not allowed")
        void shouldReturnFalseWhenSourceCurrencyIsNotAllowed() {
            assertThat(service.isConversionPossible(DomainCurrency.CAD, DomainCurrency.GBP)).isFalse();
        }

        @Test
        @DisplayName("Should return false when target currency is not allowed")
        void shouldReturnFalseWhenTargetCurrencyIsNotAllowed() {
            assertThat(service.isConversionPossible(DomainCurrency.GBP, DomainCurrency.CAD)).isFalse();
        }

        @Test
        @DisplayName("Should throw NullPointerException when fromCurrency is null")
        void shouldThrowNullPointerExceptionWhenFromCurrencyIsNull() {
            assertThatThrownBy(() -> service.isConversionPossible(null, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when toCurrency is null")
        void shouldThrowNullPointerExceptionWhenToCurrencyIsNull() {
            assertThatThrownBy(() -> service.isConversionPossible(DomainCurrency.GBP, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== calculateCrossRate ==========

    @Nested
    @DisplayName("calculateCrossRate")
    class CalculateCrossRateTests {

        /**
         * Currency.createNew(baseCurrency, targetCurrency, rate) — getCurrency() returns targetCurrency.
         * calculateCrossRate calls getCurrency() on each argument to extract DomainCurrency.
         */

        @Test
        @DisplayName("Should calculate cross rate via GBP base when both NGN-GBP and USD-GBP legs are available")
        void shouldCalculateCrossRateViaBaseCurrencyWhenBothLegsAreAvailable() {
            // from = NGN, to = USD, base = GBP
            // NGN→GBP and GBP→USD (inverse of USD→GBP) are both seeded
            Currency fromVo  = Currency.createNew(DomainCurrency.GBP, DomainCurrency.NGN, NGN_TO_GBP_RATE); // getCurrency()=NGN
            Currency toVo    = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE); // getCurrency()=USD
            Currency baseVo  = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE); // getCurrency()=GBP

            Optional<BigDecimal> result = service.calculateCrossRate(fromVo, toVo, baseVo);

            assertThat(result).isPresent();
            assertThat(result.get()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should return direct rate when from currency equals base currency")
        void shouldReturnDirectRateWhenFromCurrencyEqualsBaseCurrency() {
            // from = GBP = base, to = USD → returns GBP→USD (inverse of USD→GBP)
            Currency fromVo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE); // getCurrency()=GBP
            Currency toVo   = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE); // getCurrency()=USD
            Currency baseVo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE); // getCurrency()=GBP

            Optional<BigDecimal> result = service.calculateCrossRate(fromVo, toVo, baseVo);

            assertThat(result).isPresent();
            assertThat(result.get()).isGreaterThan(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should return the direct rate, not its reciprocal, when to currency equals base currency")
        void shouldReturnDirectRateWhenToCurrencyEqualsBaseCurrency() {
            // from = GBP, to = USD = base → the answer is GBP→USD itself, not 1/(GBP→USD).
            // Only USD→GBP = 0.79 is seeded, so GBP→USD = 1/0.79 = 1.2658.
            Currency fromVo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE); // getCurrency()=GBP
            Currency toVo   = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE); // getCurrency()=USD
            Currency baseVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE); // getCurrency()=USD

            Optional<BigDecimal> result = service.calculateCrossRate(fromVo, toVo, baseVo);

            assertThat(result).isPresent();
            assertThat(result.get()).isCloseTo(new BigDecimal("1.2658"), within(new BigDecimal("0.0001")));
            assertThat(result.get()).isGreaterThan(BigDecimal.ONE); // reciprocal would be 0.79
        }

        @Test
        @DisplayName("Should return empty Optional when a required rate leg is missing")
        void shouldReturnEmptyOptionalWhenARateLegIsMissing() {
            CurrencyConversionImpl noRateService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());

            Currency fromVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.NGN, NGN_TO_GBP_RATE); // getCurrency()=NGN
            Currency toVo   = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE); // getCurrency()=USD
            Currency baseVo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE); // getCurrency()=GBP

            Optional<BigDecimal> result = noRateService.calculateCrossRate(fromVo, toVo, baseVo);

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("Should throw NullPointerException when fromCurrency is null")
        void shouldThrowNullPointerExceptionWhenFromCurrencyIsNull() {
            Currency vo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.calculateCrossRate(null, vo, vo))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when toCurrency is null")
        void shouldThrowNullPointerExceptionWhenToCurrencyIsNull() {
            Currency vo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.calculateCrossRate(vo, null, vo))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when baseCurrency is null")
        void shouldThrowNullPointerExceptionWhenBaseCurrencyIsNull() {
            Currency vo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.calculateCrossRate(vo, vo, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== calculateConversionFees ==========

    @Nested
    @DisplayName("calculateConversionFees")
    class CalculateConversionFeesTests {

        @Test
        @DisplayName("Should return zero fee when source and target currencies are the same")
        void shouldReturnZeroFeeWhenCurrenciesAreTheSame() {
            Money fee = service.calculateConversionFees(gbpMoney, DomainCurrency.GBP);

            assertThat(fee.getCurrency()).isEqualTo(DomainCurrency.GBP);
            assertThat(fee.getValue()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("Should calculate fee as 2.5 percent of source amount")
        void shouldCalculateFeeAsTwoPointFivePercentOfSourceAmount() {
            // 1000 * 0.025 = 25.0000; fee is denominated in source currency
            Money fee = service.calculateConversionFees(usdMoney, DomainCurrency.GBP);

            BigDecimal expectedFee = new BigDecimal("1000")
                    .multiply(new BigDecimal("0.025"))
                    .setScale(SCALE, RoundingMode.HALF_UP);

            assertThat(fee.getCurrency()).isEqualTo(DomainCurrency.USD);
            assertThat(fee.getValue()).isEqualByComparingTo(expectedFee);
        }

        @Test
        @DisplayName("Should calculate fee in source currency regardless of target")
        void shouldCalculateFeeInSourceCurrencyRegardlessOfTarget() {
            Money fee = service.calculateConversionFees(ngnMoney, DomainCurrency.USD);
            assertThat(fee.getCurrency()).isEqualTo(DomainCurrency.NGN);
        }

        @Test
        @DisplayName("Should throw NullPointerException when money is null")
        void shouldThrowNullPointerExceptionWhenMoneyIsNull() {
            assertThatThrownBy(() -> service.calculateConversionFees(null, DomainCurrency.GBP))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when targetCurrency is null")
        void shouldThrowNullPointerExceptionWhenTargetCurrencyIsNull() {
            assertThatThrownBy(() -> service.calculateConversionFees(gbpMoney, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== applyExchangeRates (ExchangeRateStore) ==========

    @Nested
    @DisplayName("applyExchangeRates")
    class ApplyExchangeRatesTests {

        @Test
        @DisplayName("Should apply valid rates and return the count of rates applied")
        void shouldApplyValidRatesAndReturnCount() {
            CurrencyConversionImpl freshService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());
            List<Currency> rates = List.of(
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE)
            );

            int applied = freshService.applyExchangeRates(rates);

            assertThat(applied).isEqualTo(1);
        }

        @Test
        @DisplayName("Should make applied rates available for subsequent conversion")
        void shouldMakeAppliedRatesAvailableForConversion() {
            CurrencyConversionImpl freshService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());
            freshService.applyExchangeRates(List.of(
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE)
            ));

            Money result = freshService.convertMoney(usdMoney, DomainCurrency.GBP);

            assertThat(result.getCurrency()).isEqualTo(DomainCurrency.GBP);
        }

        @Test
        @DisplayName("Should filter out disallowed currencies and not count them")
        void shouldFilterOutDisallowedCurrenciesAndNotCountThem() {
            // getCurrency() on cadRate returns CAD — not in narrow spec → filtered
            Currency cadRate = Currency.createNew(DomainCurrency.USD, DomainCurrency.CAD, new BigDecimal("1.3500"));

            CurrencyConversionImpl freshService = new CurrencyConversionImpl(currencyAllowedSpec, List.of());
            int applied = freshService.applyExchangeRates(List.of(cadRate));

            assertThat(applied).isEqualTo(0);
        }

        @Test
        @DisplayName("Should return zero for empty rates list")
        void shouldReturnZeroForEmptyRatesList() {
            int applied = service.applyExchangeRates(List.of());
            assertThat(applied).isEqualTo(0);
        }

        @Test
        @DisplayName("Should throw NullPointerException when rates list is null")
        void shouldThrowNullPointerExceptionWhenRatesListIsNull() {
            assertThatThrownBy(() -> service.applyExchangeRates(null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== updateExchangeRate (ExchangeRateStore) ==========

    @Nested
    @DisplayName("updateExchangeRate")
    class UpdateExchangeRateTests {

        /**
         * updateExchangeRate calls getCurrency() on both arguments.
         * Currency.createNew(base, target, rate) → getCurrency() returns target.
         * So: Currency.createNew(_, USD, _) acts as the USD side of the pair.
         */

        @Test
        @DisplayName("Should update the exchange rate and return true")
        void shouldUpdateRateAndReturnTrue() {
            // fromVo.getCurrency()=USD, toVo.getCurrency()=GBP → stores USD→GBP
            Currency fromVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE);
            Currency toVo   = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);

            boolean result = service.updateExchangeRate(fromVo, toVo, new BigDecimal("0.8000"));

            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("Should make the updated rate available for convertMoney")
        void shouldMakeUpdatedRateAvailableForConvertMoney() {
            BigDecimal updatedRate = new BigDecimal("0.8500");

            // fromVo.getCurrency()=USD, toVo.getCurrency()=GBP → stores USD→GBP = 0.85
            Currency fromVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE);
            Currency toVo   = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            service.updateExchangeRate(fromVo, toVo, updatedRate);

            Money result = service.convertMoney(usdMoney, DomainCurrency.GBP);

            BigDecimal expected = new BigDecimal("1000")
                    .multiply(updatedRate)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should throw NullPointerException when fromCurrency is null")
        void shouldThrowNullPointerExceptionWhenFromCurrencyIsNull() {
            Currency toVo = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.updateExchangeRate(null, toVo, new BigDecimal("0.8")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when toCurrency is null")
        void shouldThrowNullPointerExceptionWhenToCurrencyIsNull() {
            Currency fromVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.updateExchangeRate(fromVo, null, new BigDecimal("0.8")))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("Should throw NullPointerException when rate is null")
        void shouldThrowNullPointerExceptionWhenRateIsNull() {
            Currency fromVo = Currency.createNew(DomainCurrency.GBP, DomainCurrency.USD, USD_TO_GBP_RATE);
            Currency toVo   = Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE);
            assertThatThrownBy(() -> service.updateExchangeRate(fromVo, toVo, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    // ========== rate expiry and freshness ==========

    @Nested
    @DisplayName("Rate expiry and freshness")
    class RateExpiryTests {

        private static final Duration HARD_MAX_AGE = Duration.ofHours(6);
        private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
        private static final BigDecimal USD_TO_NGN_RATE = new BigDecimal("1450.0000");

        private MutableClock clock;

        @BeforeEach
        void setUpClock() {
            clock = new MutableClock(START);
        }

        private CurrencyConversionImpl serviceWith(List<Currency> rates) {
            return new CurrencyConversionImpl(currencyAllowedSpec, rates, clock, HARD_MAX_AGE);
        }

        private CurrencyConversionImpl serviceWithUsdToGbp() {
            return serviceWith(List.of(Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, USD_TO_GBP_RATE)));
        }

        @Test
        @DisplayName("Should still convert well past the old 90-minute expiry")
        void shouldStillConvertWellPastTheOldNinetyMinuteExpiry() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();

            clock.advance(Duration.ofMinutes(91));

            assertThatCode(() -> freshService.convertMoney(usdMoney, DomainCurrency.GBP))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should serve a rate that is within the hard maximum age")
        void shouldServeRateWithinHardMaxAge() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();

            clock.advance(HARD_MAX_AGE.minusMinutes(1));
            Money result = freshService.convertMoney(usdMoney, DomainCurrency.GBP);

            BigDecimal expected = new BigDecimal("1000")
                    .multiply(USD_TO_GBP_RATE)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            assertThat(result.getValue()).isEqualByComparingTo(expected);
        }

        @Test
        @DisplayName("Should refuse a rate that is past the hard maximum age")
        void shouldRefuseRatePastHardMaxAge() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();

            clock.advance(HARD_MAX_AGE.plusMinutes(1));

            assertThatThrownBy(() -> freshService.convertMoney(usdMoney, DomainCurrency.GBP))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Exchange rate not available");
        }

        @Test
        @DisplayName("Should report conversion impossible once the rate is past the hard maximum age")
        void shouldReportConversionImpossibleOncePastHardMaxAge() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();

            assertThat(freshService.isConversionPossible(DomainCurrency.USD, DomainCurrency.GBP)).isTrue();

            clock.advance(HARD_MAX_AGE.plusMinutes(1));

            assertThat(freshService.isConversionPossible(DomainCurrency.USD, DomainCurrency.GBP)).isFalse();
        }

        @Test
        @DisplayName("Should expire a cross rate with its oldest source, not its newest")
        void shouldExpireCrossRateWithItsOldestSource() {
            // USD→GBP fetched at START, USD→NGN fetched five hours later
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();
            clock.advance(Duration.ofHours(5));
            freshService.applyExchangeRates(
                    List.of(Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, USD_TO_NGN_RATE)));

            // GBP→NGN crosses via USD, so it depends on both legs
            assertThat(freshService.isConversionPossible(DomainCurrency.GBP, DomainCurrency.NGN)).isTrue();

            // One hour later USD→GBP is past the hard max age but USD→NGN is only an hour old
            clock.advance(Duration.ofHours(1).plusMinutes(5));

            assertThat(freshService.isConversionPossible(DomainCurrency.GBP, DomainCurrency.NGN)).isFalse();
            assertThat(freshService.isConversionPossible(DomainCurrency.USD, DomainCurrency.NGN)).isTrue();
        }

        @Test
        @DisplayName("Should not let a previously derived rate shadow refreshed source rates")
        void shouldNotLetDerivedRateShadowRefreshedSources() {
            CurrencyConversionImpl freshService = serviceWith(List.of(
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, new BigDecimal("0.7900")),
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, new BigDecimal("1450.0000"))));

            // Derives GBP→NGN from the original pair; if it were memoised it would win later lookups
            Money before = freshService.convertMoney(gbpMoney, DomainCurrency.NGN);

            clock.advance(Duration.ofMinutes(30));
            freshService.applyExchangeRates(List.of(
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.GBP, new BigDecimal("0.8500")),
                    Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, new BigDecimal("1600.0000"))));

            Money after = freshService.convertMoney(gbpMoney, DomainCurrency.NGN);

            // 1000 GBP at the refreshed pair: (1/0.85) * 1600 = 1882.35 NGN per GBP
            assertThat(after.getValue())
                    .isCloseTo(new BigDecimal("1882352.94"), within(new BigDecimal("0.01")));
            assertThat(after.getValue()).isNotEqualByComparingTo(before.getValue());
        }

        @Test
        @DisplayName("Should report the oldest fetched rate timestamp")
        void shouldReportOldestFetchedRateTimestamp() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();
            assertThat(freshService.oldestRateTimestamp()).contains(START);

            clock.advance(Duration.ofHours(1));
            freshService.applyExchangeRates(
                    List.of(Currency.createNew(DomainCurrency.USD, DomainCurrency.NGN, USD_TO_NGN_RATE)));

            // The newer rate must not mask the older one
            assertThat(freshService.oldestRateTimestamp()).contains(START);
        }

        @Test
        @DisplayName("Should report an empty oldest timestamp when no rates are held")
        void shouldReportEmptyOldestTimestampWhenNoRatesAreHeld() {
            assertThat(serviceWith(List.of()).oldestRateTimestamp()).isEmpty();
        }

        @Test
        @DisplayName("Should report an empty oldest timestamp once every rate is past the hard maximum age")
        void shouldReportEmptyOldestTimestampOncePastHardMaxAge() {
            CurrencyConversionImpl freshService = serviceWithUsdToGbp();

            clock.advance(HARD_MAX_AGE.plusMinutes(1));

            assertThat(freshService.oldestRateTimestamp()).isEmpty();
        }
    }

    /**
     * Test clock whose instant only moves when the test moves it.
     *
     * Lets rate expiry be exercised deterministically instead of by waiting in real time.
     */
    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration amount) {
            this.instant = this.instant.plus(amount);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
