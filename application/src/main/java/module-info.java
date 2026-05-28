module application {

    requires transitive domain;
    requires reactor.core;
    requires org.slf4j;
    requires static lombok;
    requires org.reactivestreams;

    exports dev.golibe_fx.pricing_currency_microservice.application.in;
    exports dev.golibe_fx.pricing_currency_microservice.application.out;
    exports dev.golibe_fx.pricing_currency_microservice.application.usecases;
    exports dev.golibe_fx.pricing_currency_microservice.application.in.result;

}