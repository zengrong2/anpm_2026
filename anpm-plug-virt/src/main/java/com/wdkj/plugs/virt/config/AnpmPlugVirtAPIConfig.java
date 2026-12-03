//package com.wdkj.plugs.virt.config;
//
//import com.wdkj.plugs.core.constant.Constants;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import springfox.documentation.builders.ApiInfoBuilder;
//import springfox.documentation.builders.ParameterBuilder;
//import springfox.documentation.builders.PathSelectors;
//import springfox.documentation.builders.RequestHandlerSelectors;
//import springfox.documentation.schema.ModelRef;
//import springfox.documentation.service.ApiInfo;
//import springfox.documentation.service.ApiKey;
//import springfox.documentation.service.Contact;
//import springfox.documentation.service.Parameter;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
//
//import java.util.*;
//
//
//@EnableSwagger2
//@Configuration
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//public class AnpmPlugVirtAPIConfig {
//
//    @Autowired
//    private ISwaggerConfigurationService swaggerConfigurationService;
//
//    @Bean
//    public Docket buildAnpmPlugVirtHostAPI() {
//        boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-virtHost");
//        ApiInfo apiInfo = new ApiInfoBuilder().title(EnumTypeHandleUtils.getMessage("virtHost")).version("V2.0.0")
//                .description(EnumTypeHandleUtils.getMessage("checkoutReport.AD"))
//                .contact(new Contact("wangqichao", null, "wangqichao@iwangding.com")).build();
//        ParameterBuilder tokenParameter = new ParameterBuilder();
//        tokenParameter.name(Constants.TOKEN_ID).description(EnumTypeHandleUtils.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//                .parameterType("header").required(true).build();
//        List<Parameter> operationParameters = new ArrayList<Parameter>();
//        operationParameters.add(tokenParameter.build());
//        return new Docket(DocumentationType.SWAGGER_2).groupName("AnpmPlugVirtHostAPIGroup")
//                .protocols(new LinkedHashSet<String>(Arrays.asList("https", "http"))).apiInfo(apiInfo).select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.virt.web")).paths(PathSelectors.any())
//                .build().enable(isEnableds)
//                .securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//                .globalOperationParameters(operationParameters);
//
//    }
//
//}
