Feature: Price Rule Creation Management
  As a system administrator or End User
  I want to create and validate price rules for events
  So that I can establish pricing and vote costs for the Golibe FX platform




  # UC1: Create Price Rule
  Scenario Outline: Create price rule with various configurations
    Given an event with ID "<eventId>" and edition "<editionId>" exist
    And a coupon "<coupon>" of type "<couponType>" with "<couponDiscount>" discount and "<couponMaxUsers>" max users is configured
    When the <actor> creates a price rule:
      | editionId   | eventId   | price   | currency   | minQty   | stepQty   | cap        |
      | <editionId> | <eventId> | <price> | <currency> | <minQty> | <stepQty> | <capValue> |
    Then the price rule should be created successfully
    And the price rule should have status "ACTIVE"

    Examples:
      | eventId                              | editionId | actor     | price  | currency | minQty | stepQty | capValue | coupon    | couponType   | couponDiscount | couponMaxUsers | assertion                                 |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786 | EDN-001   | admin     | 10.00  | USD      | 1      | 1       |          |           |              |                |                | the vote price should be "10.00" USD      |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786 | EDN-002   | organizer | 5.00   | GBP      | 5      | 5       | 100      |           |              |                |                | the maximum vote cap should be 100        |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786 | EDN-003   | admin     | 100.00 | NGN      | 10     | 10      | 1000     |           |              |                |                | the cap should be 1000                    |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786 | EDN-020   | admin     | 100.00 | USD      | 1      | 1       |          | LAUNCH25  | PERCENTAGE   | 25             | 100            | the coupon "LAUNCH25" should be applied   |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786 | EDN-021   | admin     | 50.00  | USD      | 5      | 5       |          | FLATOFF10 | FIXED_AMOUNT | 10.00          | 100            | the effective price should be "40.00" USD |

  # Edge Cases & Validation
  Scenario Outline: Create price rule edge cases and validation
    Given an event with ID "<eventId>" and edition "<editionId>" exist
    When the admin attempts to create a price rule with:
      | editionId   | eventId   | price   | currency   | minQty   | stepQty   | cap        |
      | <editionId> | <eventId> | <price> | <currency> | <minQty> | <stepQty> | <capValue> |
    Then <outcome>
    And <validation>

    Examples:
      | eventId                                 | editionId | price     | currency | minQty | stepQty | capValue | outcome                                        | validation                                            |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786030 | EDN-030   | 0.01      | USD      | 1      | 1       |          | the price rule should be created successfully | the vote price should be "0.01" USD                   |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786031 | EDN-031   | 999999.99 | USD      | 1000   | 100     | 10000    | the price rule should be created successfully | the maximum vote cap should be 10000                  |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786032 | EDN-032   | 10.00     | USD      | 100    | 10      | 100      | the creation should fail                      | the error should indicate "minimum price requirements" |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786040 | EDN-040   | 10.00     | XYZ      | 1      | 1       |          | the creation should fail                      | the error should indicate "currency did not meet"     |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786041 | EDN-041   | -10.00    | USD      | 1      | 1       |          | the creation should fail                      | the error should indicate "must be larger or equal to zero" |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786042 | EDN-042   | 10.00     | USD      | 0      | 1       |          | the creation should fail                      | the error should indicate "minQty must be positive"   |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786043 | EDN-043   | 10.00     | USD      | 1      | 0       |          | the creation should fail                      | the error should indicate "stepQty must be positive"  |
      | 7a1029dd-dc95-4c0d-bffe-5e7c21959786044 | EDN-044   | 10.00     | USD      | 100    | 10      | 50       | the creation should fail                      | the error should indicate "Cap must be greater than"  |

  # Missing Fields Validation
  Scenario Outline: Fail to create with missing required fields
    When the admin attempts to create a price rule missing <field>
    Then the creation should fail
    And the error should indicate "<field>"

    Examples:
      | field       |
      | editionId   |
      | eventId     |
      | priceAmount |
      | policyId    |



  # Multiple Rules
  Scenario: Create multiple price rules for different editions and currencies
    Given an event with ID "7a1029dd-dc95-4c0d-bffe-5e7c21959786060" exists
    And editions with IDs "EDN-061", "EDN-062", "EDN-063" exist
    When the admin creates price rules for all editions:
      | editionId | eventId                                 | price   | currency |
      | EDN-061   | 7a1029dd-dc95-4c0d-bffe-5e7c21959786060 | 10.00   | USD      |
      | EDN-062   | 7a1029dd-dc95-4c0d-bffe-5e7c21959786060 | 8.00    | GBP      |
      | EDN-063   | 7a1029dd-dc95-4c0d-bffe-5e7c21959786060 | 5000.00 | NGN      |
    Then all price rules should be created successfully
    And each should support its designated currency