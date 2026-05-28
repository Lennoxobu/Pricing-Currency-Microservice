package dev.golibe_fx.pricing_currency_microservice.domain.vo;

import java.math.BigDecimal;
import java.util.Objects;

import dev.golibe_fx.pricing_currency_microservice.domain.exception.CurrencyNotAllowedException;
import dev.golibe_fx.pricing_currency_microservice.domain.specification.CurrencyAllowedSpecification;

public final class Money {

    //........Business fields
    private final DomainCurrency currency;
    private final BigDecimal value;




    //........Constructor
    private Money(DomainCurrency currency, BigDecimal value, CurrencyAllowedSpecification currencySpec ) throws CurrencyNotAllowedException {

        //Write code to throw an exception if the currencies allowed specification is not met;

        currencySpec = Objects.requireNonNull(currencySpec, "Currency specification");

        if (!currencySpec.isSatisfiedBy(currency))
            // Make sure to throw domain exception
            throw new CurrencyNotAllowedException("This currency did not meet the our currencies allowed specifications , please change to an acceptable currency ");


        if (value.compareTo(BigDecimal.ZERO) < 0 )
            // Make sure to throw domain exception
            throw new IllegalArgumentException("Incorrect number entry value of money must be larger or equal to zero ");

        this.currency = Objects.requireNonNull(currency, "Currency ");
        this.value = Objects.requireNonNull(value, "Value");


    }



    public static Money zero (DomainCurrency currency , CurrencyAllowedSpecification spec ) {
        return new Money(currency , BigDecimal.ZERO, spec);
    }


    /** Creates Money from a long (whole
     units). */
    public static Money of(DomainCurrency
                                   currency, long amount,
                           CurrencyAllowedSpecification spec) {
        return new Money(currency,
                BigDecimal.valueOf(amount), spec);
    }

    /** Creates Money from a String (exact
     decimal representation). */
    public static Money of(DomainCurrency
                                   currency, String amount,
                           CurrencyAllowedSpecification spec) {
        return new Money(currency, new
                BigDecimal(amount), spec);
    }

    /** Creates Money from an existing
     BigDecimal. */
    public static Money of(DomainCurrency
                                   currency, BigDecimal amount,
                           CurrencyAllowedSpecification spec) {
        return new Money(currency, amount,
                spec);
    }








    //............Getters
    public DomainCurrency getCurrency() { return currency; }
    public BigDecimal getValue() { return value; }

}
