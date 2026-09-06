package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.forex;

import dev.golibe_fx.pricing_currency_microservice.application.out.ForexRateProviderOutputPort;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.Currency;
import dev.golibe_fx.pricing_currency_microservice.domain.vo.DomainCurrency;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.forex.dto.FrankfurterErrorResponse;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.forex.dto.FrankfurterRateApiResponse;
import dev.golibe_fx.pricing_currency_microservice.infrastructure.exception.ExchangeRateUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;


/**
 * Fetches live foreign exchange rates from the Frankfurter API.
 *
 * A single-pair lookup uses the provider's rate endpoint; a bulk refresh uses its rates
 * endpoint, which quotes every currency it knows against one base in a single response and
 * is narrowed here to the currencies the domain models. Failures are logged and turned into
 * an empty result rather than an error signal: the caller keeps serving the rates it
 * already holds, and the domain's own maximum rate age is what ultimately refuses a
 * conversion.
 *
 * @see ForexRateProviderOutputPort
 */
@Service
@Profile({"local-fx-rate" , "docker-fx-rate"})
public class SpringForexRateProviderAdapter implements ForexRateProviderOutputPort {

    private static final Logger log = LoggerFactory.getLogger(SpringForexRateProviderAdapter.class);

    /** Endpoint quoting every currency the provider knows against a single base. */
    private static final String ALL_RATES_PATH = "/v2/rates";

    /** How long a bulk call may run before the rates already held are preferred over waiting. */
    private static final Duration PROVIDER_TIMEOUT = Duration.ofSeconds(5);


    private final WebClient webClient;
    private final String baseUrl;

    /**
     * Constructs the adapter against the configured provider.
     *
     * @param baseUrl root URL of the forex provider, e.g. https://api.frankfurter.dev
     */
    public SpringForexRateProviderAdapter(@Value("${frankfurter.api.base-url}") String baseUrl) {

        this.baseUrl = Objects.requireNonNull(baseUrl, "No base url provided");


        this.webClient = WebClient.builder()
                .baseUrl(this.baseUrl)
                .build();
    }

    /**
     * Fetches the current exchange rate between two currencies.
     * <p>
     * Returns an empty Mono when the provider is unreachable or the currency
     * pair is unsupported, allowing the caller to decide on fallback strategy.
     *
     * @param from the source currency
     * @param to   the target currency
     * @return Mono emitting a Currency VO with the live rate, or empty on failure
     */
    @Override
    public Mono<Currency> fetchRate(DomainCurrency from, DomainCurrency to) {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");



        // Remove the try catch block
        // Mono and flux do not work like this

            return webClient.get()
                    .uri("/v2/rate/{base}/{quote}", from, to)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, res ->
                            res.bodyToMono(FrankfurterErrorResponse.class)
                                    .map(err -> new ExchangeRateUnavailableException(err.message())))
                    .bodyToMono(FrankfurterRateApiResponse.class)
                    .map (response -> Currency.createNew(DomainCurrency.valueOf(response.base()),
                            DomainCurrency.valueOf(response.quote()), response.rate()))
                    .timeout(PROVIDER_TIMEOUT)
                    .subscribeOn(Schedulers.boundedElastic())
                    .doOnSubscribe( s -> log.info("getting FX rates for {} to {}" , from , to ))
                    .doOnSuccess(s -> log.info("FX rates for {} to {} success" , to , from))
                    .onErrorResume(ex  -> {
                        log.error("Error: {} trying to access FX rates {} to {}", ex.getClass().getSimpleName(), from, to);
                        return Mono.empty();
                    });

    }

    /**
     * Fetches all supported exchange rates relative to a given base currency.
     * <p>
     * Used during bulk cache refresh to populate all known pairs in a single
     * external API call, reducing round trips compared to fetching pairs individually.
     * The provider quotes its entire currency list against the base, so the response is
     * narrowed here to the currencies the domain actually models.
     *
     * @param base the base currency for which all rates are fetched
     * @return Flux emitting Currency VOs representing rates against the base currency,
     *         or empty when the provider is unreachable or rejects the request
     */
    @Override
    public Flux<Currency> fetchAllRatesFor(DomainCurrency base) {
        Objects.requireNonNull(base, "base must not be null");

        Map<String, DomainCurrency> requestedQuotesByCode = Arrays.stream(DomainCurrency.values())
                .filter(quote -> quote != base)
                .collect(Collectors.toUnmodifiableMap(Enum::name, quote -> quote));

        return webClient.get()
                .uri(uriBuilder -> uriBuilder.path(ALL_RATES_PATH)
                        .queryParam("base", base.name())
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .onStatus(HttpStatusCode::isError, response ->
                        response.bodyToMono(FrankfurterErrorResponse.class)
                                .map(error -> new ExchangeRateUnavailableException(error.message())))
                .bodyToFlux(FrankfurterRateApiResponse.class)
                .timeout(PROVIDER_TIMEOUT)
                .filter(rateResponse -> isUsableQuote(rateResponse, requestedQuotesByCode))
                .map(rateResponse -> Currency.createNew(base,
                        requestedQuotesByCode.get(rateResponse.quote()),
                        rateResponse.rate()))
                .doOnComplete(() -> log.info("FX rates for base {} success", base))
                .onErrorResume(error -> {
                    log.error("Error occurred: {} - {}" , error.getClass().getSimpleName() , error.getMessage() );
                    return Flux.empty();
                })
                .doOnSubscribe(subscription -> log.info("Getting FX rates for base {} ......", base));
    }

    /**
     * Decides whether a quote returned by the provider can become a Currency value object.
     * <p>
     * The bulk endpoint quotes every currency the provider knows, including the base
     * against itself, so anything outside the requested set is discarded. Rates the
     * Currency value object would reject are discarded here as well, because collectList
     * downstream drops the whole batch when a single element throws.
     *
     * @param rateResponse          a single quote from the provider
     * @param requestedQuotesByCode the currencies being asked for, keyed by ISO code
     * @return true when the quote should be converted into a Currency
     */
    private static boolean isUsableQuote(FrankfurterRateApiResponse rateResponse,
                                         Map<String, DomainCurrency> requestedQuotesByCode) {

        return requestedQuotesByCode.containsKey(rateResponse.quote())
                && rateResponse.rate() != null
                && rateResponse.rate().compareTo(BigDecimal.ZERO) > 0;
    }


}
