Feature: Currency Exchange Operations
  As a pricing and currency service
  I want to perform currency exchange operations
  So that price rules can support multiple currencies across the Golibe FX platform

  Background:
    Given the pricing and currency service is running

  # UC7: Currency Exchange Operations
  Scenario Outline: Convert price between currencies
    Given a price of "<amount>" in "<fromCurrency>" exists
    When the service converts the price to "<toCurrency>"
    Then the conversion should be successful
    And the converted price should be approximately "<expectedAmount>" <toCurrency>
    And the exchange rate should be recorded

    Examples:
      | amount | fromCurrency | toCurrency | expectedAmount |
      | 100.00 | USD          | GBP        | 79.00          |
      | 100.00 | GBP          | NGN        | 183544.30      |
      | 10.00  | USD          | NGN        | 14500.00       |
      | 150.00 | GBP          | USD        | 189.87         |
      | 50.00  | NGN          | USD        | 0.03           |

  # Exchange Rate Updates
  Scenario Outline: Update exchange rates
    Given exchange rate USD to GBP is <currentRate>
    When <action>
    Then <outcome>

    Examples:
      | currentRate | action                                    | outcome                                  |
      | 0.79        | admin updates exchange rate to 0.82       | new rate should be applied               |
      | 0.79        | external service pushes updated rate 0.80 | rate should be updated automatically     |
      | 0.79        | admin attempts invalid rate -0.50         | update should fail with validation error |

  # Error Handling
  Scenario Outline: Reject invalid currency conversion requests
    When the service attempts to convert from "<fromCurrency>" to "<toCurrency>"
    Then <outcome>

    Examples:
      | fromCurrency | toCurrency | outcome                                          |
      | USD          | XYZ        | conversion should fail with unsupported currency |
      | INVALID      | USD        | conversion should fail with validation error     |

  Scenario: Conversion fails when exchange rate is zero
    When the service converts "100.00" USD to GBP using rate "0.00"
    Then conversion should fail with invalid rate error
