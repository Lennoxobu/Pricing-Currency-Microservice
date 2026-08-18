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
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;


/**
 * Fetches live foreign exchange rates from the Frankfurter API.
 *
 * Both operations use the same latest-rates endpoint, which quotes every requested
 * currency against one base in a single response. Failures are logged and turned into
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


    private final WebClient webClient;
    private final String apiKey;
    private final String baseUrl;

    /**
     * Constructs the adapter against the configured provider.
     *
     * @param baseUrl root URL of the forex provider, e.g. https://api.frankfurter.dev
     * @param apiKey credential for providers that require one; Frankfurter does not,
     *               so this defaults to empty rather than failing startup
     */
    public SpringForexRateProviderAdapter(@Value("${exchange.api.base-url}") String baseUrl,
                                          @Value("${exchange.api.key:}") String apiKey) {

        this.baseUrl = Objects.requireNonNull(baseUrl, "No base url provided");
        this.apiKey = apiKey == null ? "" : apiKey;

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

        try {
            log.info("Getting FX rates for {} to {} ......", to ,from );
            FrankfurterRateApiResponse response = webClient.get()
                    .uri("/v2/rate/{base}/{quote}", from, to)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, res ->
                            res.bodyToMono(FrankfurterErrorResponse.class)
                                    .map(err -> new ExchangeRateUnavailableException(err.message())))
                    .bodyToMono(FrankfurterRateApiResponse.class)
                    .timeout(Duration.ofSeconds(5))
                    .subscribeOn(Schedulers.boundedElastic())
                    .block();


            log.info("FX rates for {} to {} success" , to , from);

            return Mono.just( Currency.createNew(DomainCurrency.valueOf(response.base()),
                    DomainCurrency.valueOf(response.quote()), response.rate()));


        } catch (WebClientException | ExchangeRateUnavailableException e) {
           log.error("Error in getting rates for  {} to  {} :  {}", to , from , e.getMessage());
        }
        return null;
    }

    /**
     * Fetches all supported exchange rates relative to a given base currency.
     * <p>
     * Used during bulk cache refresh to populate all known pairs in a single
     * external API call, reducing round trips compared to fetching pairs individually.
     *
     * @param base the base currency for which all rates are fetched
     * @return Flux emitting Currency VOs representing rates against the base currency
     */
    @Override
    public Flux<Currency> fetchAllRatesFor(DomainCurrency base) {
        Objects.requireNonNull(base, "base must not be null");

        List<DomainCurrency> quotes = Arrays.stream(DomainCurrency.values())
                .filter(currency -> currency != base)
                .toList();



    }


}
