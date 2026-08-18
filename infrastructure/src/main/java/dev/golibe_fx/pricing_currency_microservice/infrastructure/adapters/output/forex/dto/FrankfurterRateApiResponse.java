package dev.golibe_fx.pricing_currency_microservice.infrastructure.adapters.output.forex.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FrankfurterRateApiResponse(
        String result ,
        @JsonProperty("base") String base,
        @JsonProperty("quote") String quote,
        @JsonProperty("rate") BigDecimal rate
        ) {

        public boolean isSuccess () {
                return "success".equals(result);
        }
}
