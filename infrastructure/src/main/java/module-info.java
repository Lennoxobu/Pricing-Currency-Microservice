module infrastructure {
    requires domain;
    requires application;




    // Messaging / Kafka / Avro

    requires kafka.clients;
    requires kafka.avro.serializer;
    requires org.apache.avro;
    requires org.mapstruct;


    // Spring Framework

    requires spring.kafka;
    requires spring.context;
    requires spring.core;
    requires spring.beans;




    // Spring Boot
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires kafka.schema.registry.client;
    requires org.slf4j;
    requires spring.data.jpa;
    requires reactor.core;
    requires static lombok;
    requires jakarta.persistence;
    requires spring.data.commons;
    requires spring.webflux;
    requires spring.web;
    requires spring.boot.starter.webflux;
    requires com.fasterxml.jackson.annotation;
    requires org.reactivestreams;
    requires spring.tx;
    requires jakarta.annotation;


}