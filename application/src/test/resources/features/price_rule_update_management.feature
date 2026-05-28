Feature: Price Rule Update Management
  As a system administrator or event organizer
  I want to update and manage existing price rules
  So that I can modify pricing, status, and caps for the Golibe FX platform

  Background:
    Given the pricing and currency service is running

  # UC2: Update Price Rule
  Scenario Outline: Update price rule properties and apply promotions
    Given an event with ID "<eventId>" has a price rule with price "<originalPrice>" in "<currency>"
    When the admin updates the price rule <action>
    Then the update should be successful
    And <assertion>

    Examples:
      | eventId | originalPrice | currency | action                    | assertion                                 |
      | EVT-005 | 10.00         | USD      | price to "15.00"          | the price should be "15.00" USD           |
      | EVT-006 | 10.00         | USD      | currency to "GBP"         | the currency should be "GBP"              |
      | EVT-007 | 20.00         | USD      | with promotion "SUMMER25" | the price rule should have a promotion applied |

  Scenario: Fail to update price rule for non-existent event
    Given no price rule exists for event "EVT-999"
    When the admin updates the price rule for non-existent event
    Then the update should fail
    And the error should indicate "not found"

  # UC3 & UC4: Activate/Deactivate
  Scenario Outline: Change price rule status
    Given an event with ID "<eventId>" has an <currentStatus> price rule
    When <trigger>
    Then the price rule should be <result>
    And the status should be "<expectedStatus>"

    Examples:
      | eventId | currentStatus | trigger                            | result      | expectedStatus |
      | EVT-008 | inactive      | the admin activates the rule       | activated   | ACTIVE         |
      | EVT-011 | active        | admin attempts to activate again   | unchanged   | ACTIVE         |
      | EVT-012 | active        | the admin deactivates the rule     | deactivated | INACTIVE       |
      | EVT-015 | inactive      | admin attempts to deactivate again | unchanged   | INACTIVE       |

  # UC6: Apply Cap
  Scenario Outline: Apply or modify vote price cap
    Given an event with ID "<eventId>" has a price rule with price "<price>" in "USD"
    And <precondition>
    When the admin applies <action>
    Then <outcome>
    And <assertion>

    Examples:
      | eventId | price  | precondition                | action       | outcome                    | assertion                                        |
      | EVT-017 | 150.00 | no precondition             | a cap of 100 | the update should succeed  | the vote cap should be 100                       |
      | EVT-018 | 200.00 | promotion with 20% discount | a cap of 100 | the update should succeed  | the vote cap should be 100                       |
      | EVT-020 | 100.00 | no precondition             | a cap of -50 | the update should fail     | the error should indicate "Cap must be positive" |
