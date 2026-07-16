package com.togsyn.tech.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;


@Component
public class BeanConfig {

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Configuration
    public class ModelMapperConfig {

        @Bean
        public ModelMapper modelMapper() {

            ModelMapper mapper =
                    new ModelMapper();

            mapper.getConfiguration()
                    .setMatchingStrategy(
                            MatchingStrategies.STRICT);

            return mapper;
        }
    }

}

