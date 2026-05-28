Feature: Promotion Application to Price Rules
  As a system administrator or user
  I want to apply promotions to price rules
  So that discounted pricing can be offered to end users

  Background:
    Given the pricing and currency service is running

  # UC5: Apply Promotion to Price Rule
  Scenario Outline: Apply promotion to price rule with various discount types
    Given an event with ID "<eventId>" has a price rule with price "<originalPrice>" in "<currency>"
    And <promotionSetup>
    When the <actor> applies promotion "<promoCode>" to the price rule
    Then <outcome>
    And <assertion>

    Examples:
      | eventId | originalPrice | currency | promoCode  | actor | promotionSetup                                       | outcome                           | assertion                                       |
      | EVT-001 | 100.00        | USD      | SUMMER25   | admin | promotion "SUMMER25" with 25% discount exists        | application should succeed        | effective price should be "75.00" USD           |
      | EVT-002 | 50.00         | GBP      | HOLIDAY50  | user  | promotion "HOLIDAY50" with "10.00" GBP off exists    | application should succeed        | effective price should be "40.00" GBP           |
      | EVT-004 | 150.00        | GBP      | DISCOUNT20 | admin | promotion "DISCOUNT20" with 20% discount exists      | application should succeed        | effective price should be "120.00" GBP          |
      | EVT-005 | 500.00        | NGN      | FLATAMT100 | admin | promotion "FLATAMT100" with "100.00" NGN off exists  | application should succeed        | effective price should be "400.00" NGN          |
      | EVT-007 | 100.00        | GBP      | GBPONLY20  | admin | promotion "GBPONLY20" for "GBP" currency only exists | application should succeed        | currency validation should pass                 |
      | EVT-016 | 100.00        | USD      | INACTIVE20 | admin | inactive promotion "INACTIVE20" exists               | application should fail           | error should indicate "cannot be redeemed"      |
      | EVT-017 | 100.00        | USD      | EXPIRED15  | admin | expired promotion "EXPIRED15" exists                 | application should fail           | error should indicate "cannot be redeemed"      |
      | EVT-018 | 100.00        | USD      | EXHAUST99  | admin | promotion "EXHAUST99" at usage limit exists          | application should fail           | error should indicate "cannot be redeemed"      |

  # Multiple Promotions
  Scenario Outline: Manage promotions on a price rule
    Given an event with ID "<eventId>" has a price rule with price "100.00" in "USD"
    And <promotionSetup>
    When the admin <action>
    Then <outcome>
    And the effective price should be "<finalPrice>" USD

    Examples:
      | eventId | promotionSetup                                              | action                                     | outcome                        | finalPrice |
      | EVT-014 | promotion "OLDPROMO20" with 20% discount is already applied | replaces with promotion "NEWPROMO30" (30%) | old should be replaced         | 70.00      |
      | EVT-027 | promotion "SAMEPRMO25" with 25% discount is already applied | attempts to apply "SAMEPRMO25" again       | operation should be idempotent | 75.00      |
      | EVT-028 | promotion "TEMPDISC20" with 20% discount is already applied | removes promotion "TEMPDISC20"             | removal should succeed         | 100.00     |

  # Special Cases
  Scenario: Apply promotion during price rule creation
    Given promotion "EARLY10" with 10% discount exists
    When the admin creates a price rule for event "EVT-003" with price "200.00" USD and promotion "EARLY10"
    Then the price rule should be created successfully
    And the effective price should be "180.00" USD

