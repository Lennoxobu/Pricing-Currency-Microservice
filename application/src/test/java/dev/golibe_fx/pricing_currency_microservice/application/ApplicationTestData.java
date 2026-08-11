package dev.golibe_fx.pricing_currency_microservice.application;

import dev.golibe_fx.pricing_currency_microservice.application.in.PricingPolicyManagementInputPortReactiveReactive;
import dev.golibe_fx.pricing_currency_microservice.application.in.PromotionManagementInputPortReactive;
import dev.golibe_fx.pricing_currency_microservice.application.out.ExchangeRateRefreshService;
import dev.golibe_fx.pricing_currency_microservice.application.out.ForexRateProviderOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.out.CouponRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyEventPublisher;
import dev.golibe_fx.pricing_currency_microservice.application.out.PricingPolicyRepositoryOutputPort;
import dev.golibe_fx.pricing_currency_microservice.application.out.TimeProvider;
import dev.golibe_fx.pricing_currency_microservice.application.usecases.PricingPolicyManagementUsecaseReactive;
import dev.golibe_fx.pricing_currency_microservice.application.usecases.PromotionManagementUsecaseInputReactive;
import dev.golibe_fx.pricing_currency_microservice.domain.aggregate.PricingPolicy;
import dev.golibe_fx.pricing_currency_microservice.domain.entity.Coupons;
import dev.golibe_fx.pricing_currency_microservice.domain.service.CurrencyConversionService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PricingPolicyService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.PromotionApplicationService;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.CurrencyConversionImpl;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.DefaultPricingPolicyServiceImpl;
import dev.golibe_fx.pricing_currency_microservice.domain.service.impl.PromotionApplicationServiceImpl;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CouponValidSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.VotePriceSpecification;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.*;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public abstract class ApplicationTestData {


    //Specification Objects

    protected final CouponValidSpecification couponValidSpecification = new CouponValidSpecification();
    protected final CurrencyAllowedSpecification currencyAllowedSpecification = new CurrencyAllowedSpecification(List.of(DomainCurrency.USD, DomainCurrency.GBP, DomainCurrency.NGN));
    protected final VotePriceSpecification votePriceSpecification = new VotePriceSpecification();


    // Output ports instances Mocked fields

    protected final PricingPolicyEventPublisher mockedEventPub = Mockito.mock(PricingPolicyEventPublisher.class);
    protected final PricingPolicyRepositoryOutputPort mockedPolicyRepo = Mockito.mock(PricingPolicyRepositoryOutputPort.class);
    protected final CouponRepositoryOutputPort mockedCouponRepo = Mockito.mock(CouponRepositoryOutputPort.class);
    protected final TimeProvider timeProvider = Mockito.mock(TimeProvider.class);
    protected final ForexRateProviderOutputPort mockedForexRateProvider = Mockito.mock(ForexRateProviderOutputPort.class);

    // Scenarios seed rates directly through the store, so the provider stays silent and the
    // clock tracks real time — leaving the seeded rates fresh and ensureFresh() a no-op.
    {
        Mockito.when(timeProvider.now()).thenAnswer(invocation -> Instant.now());
        Mockito.when(mockedForexRateProvider.fetchAllRatesFor(any(DomainCurrency.class)))
               .thenReturn(Flux.empty());
    }


//    // Stub: identity conversion — return same amount in the target currency (1:1 rate).
//    // This prevents NPE when the domain service converts non-GBP prices to GBP for validation.
//    {
//        Mockito.when(currencyConversionService.convertMoney(any(Money.class), any(DomainCurrency.class)))
//               .thenAnswer(invocation -> {
//                   Money sourceMoney = invocation.getArgument(0);
//                   DomainCurrency targetCurrency = invocation.getArgument(1);
//                   return Money.of(targetCurrency, sourceMoney.getValue(), currencyAllowedSpecification);
//               });
//        Mockito.when(currencyConversionService.convertAmount(any(Long.class), any(DomainCurrency.class), any(DomainCurrency.class)))
//               .thenAnswer(invocation -> {
//                   Long amount = invocation.getArgument(0);
//                   DomainCurrency targetCurrency = invocation.getArgument(2);
//                   return Money.of(targetCurrency, amount, currencyAllowedSpecification);
//               });
//    }

    // Domain Services
    // Declared as the concrete type so the same instance serves both CurrencyConversionService
    // and ExchangeRateStore — two beans would mean two independent rate caches.
    protected final CurrencyConversionImpl currencyConversionService = new CurrencyConversionImpl(currencyAllowedSpecification  , List.of(Currency.createNew(DomainCurrency.USD , DomainCurrency.USD , BigDecimal.ONE ) ,
            Currency.createNew(DomainCurrency.USD , DomainCurrency.GBP , BigDecimal.valueOf(0.79)) , Currency.createNew( DomainCurrency.USD ,DomainCurrency.NGN , BigDecimal.valueOf(1450))));

    protected final ExchangeRateRefreshService exchangeRateRefreshService =
            new ExchangeRateRefreshService(mockedForexRateProvider, currencyConversionService, timeProvider);

    protected final PromotionApplicationService promotionApplicationService = new PromotionApplicationServiceImpl(couponValidSpecification, currencyConversionService, currencyAllowedSpecification);
    protected final PricingPolicyService domainService = new DefaultPricingPolicyServiceImpl(couponValidSpecification, votePriceSpecification, currencyAllowedSpecification, currencyConversionService, promotionApplicationService);


    // Application Usecase implementation

    protected final PricingPolicyManagementUsecaseReactive pricePolicyService = new PricingPolicyManagementInputPortReactiveReactive(mockedEventPub, timeProvider, domainService, mockedPolicyRepo, mockedCouponRepo, promotionApplicationService, exchangeRateRefreshService);
    protected final PromotionManagementUsecaseInputReactive promotionService = new PromotionManagementInputPortReactive(mockedEventPub, promotionApplicationService, mockedCouponRepo);



    // Sample Data

    protected final PricingPolicyId  samplePolicyId = new PricingPolicyId(UUID.randomUUID());
    protected final EditionId sampleEditionId = new EditionId(UUID.randomUUID());
    protected final EventId sampleEventId = new EventId(UUID.randomUUID());
    protected final Money sampleValidMoney = Money.of(DomainCurrency.GBP, 1000L, currencyAllowedSpecification);
    protected final VotePrice sampleVotePrice = VotePrice.create(sampleValidMoney, 5, 1);
    protected final Coupons sampleValidCoupon = Coupons.createNew("SAVES1234", "SaveTen", CouponPromoType.PERCENTAGE, 100);


    protected final PricingPolicy samplePricingPolicy = PricingPolicy.create(samplePolicyId, sampleEditionId, sampleEventId , sampleVotePrice);


    // Shared scenario state — written by any step def class so assertions in any class can read it.
    // Reset before each scenario by the @Before hook below.
    protected static Throwable sharedError;
    protected static PricingPolicy sharedPricingPolicy;
    protected static Mono<PricingPolicy> sharedPolicyResult;

    // Mocked methods


    protected void mockFindBy (PricingPolicyId mockId,  PricingPolicy mockPricingPolicy ) {

        Mockito.when(mockedPolicyRepo.findByPolicyId(mockId)).thenReturn(Mono.just(mockPricingPolicy));
    }

//    /** Ensures a coupon code satisfies CouponValidSpecification (5+ letters, 2+ digits). */
//    protected static String ensureValidCode(String code) {
//        long letters = code.chars().filter(Character::isLetter).count();
//        long digits  = code.chars().filter(Character::isDigit).count();
//        StringBuilder sb = new StringBuilder(code);
//        for (long i = letters; i < 5; i++) sb.append('X');
//        for (long i = digits;  i < 2; i++) sb.append('1');
//        return sb.toString();
//    }

}
