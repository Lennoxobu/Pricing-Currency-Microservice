module domain {
    requires java.base;
    requires java.xml;

    //Creates module for domain
    exports dev.golibe_fx.pricing_currency_microservice.domain.aggregate;
    exports dev.golibe_fx.pricing_currency_microservice.domain.exception;
    exports dev.golibe_fx.pricing_currency_microservice.domain.service;
    exports dev.golibe_fx.pricing_currency_microservice.domain.service.impl;
    exports dev.golibe_fx.pricing_currency_microservice.domain.specification;
    exports dev.golibe_fx.pricing_currency_microservice.domain.vo;
    exports dev.golibe_fx.pricing_currency_microservice.domain.event;

    // Open packages for testing
    opens dev.golibe_fx.pricing_currency_microservice.domain.aggregate;
    opens dev.golibe_fx.pricing_currency_microservice.domain.exception;
    opens dev.golibe_fx.pricing_currency_microservice.domain.service.impl;
    opens dev.golibe_fx.pricing_currency_microservice.domain.specification;
    opens dev.golibe_fx.pricing_currency_microservice.domain.vo;
    exports dev.golibe_fx.pricing_currency_microservice.domain.entity;
    opens dev.golibe_fx.pricing_currency_microservice.domain.entity;
    exports dev.golibe_fx.pricing_currency_microservice.domain.service.impl.Requests;
}