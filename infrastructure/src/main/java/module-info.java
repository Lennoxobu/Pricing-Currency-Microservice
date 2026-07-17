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



    // Spring Boot
    requires spring.boot;
    requires spring.boot.autoconfigure;



}