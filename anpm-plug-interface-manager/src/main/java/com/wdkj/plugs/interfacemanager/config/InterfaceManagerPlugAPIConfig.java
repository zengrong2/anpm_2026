//package com.wdkj.plugs.interfacemanager.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.constant.Constants;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.web.bind.annotation.RequestHeader;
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
///**
// * 接口管理接口配置类
// *
// * @author mzh
// * @date 2022/02/24
// */
//@Configuration
//@EnableSwagger2
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class InterfaceManagerPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//    @Autowired
//    private ISwaggerConfigurationService swaggerConfigurationService;
//    @Bean
//    public Docket buildInterfaceMangerPlugAPI() {
//        boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-interface-manager");
//        ApiInfo apiInfo = new ApiInfoBuilder()
//                .title(localeMessage.getMessage("interfaceManager.InterfaceManagement"))
//                .version("V2.1.0")
//                .description(localeMessage.getMessage("dashboard.AD"))
//                .contact(new Contact("mzh", null, "mizh@iwangding.com"))
//                .build();
//        ParameterBuilder tokenParameter = new ParameterBuilder();
//        tokenParameter.name(Constants.TOKEN_ID)
//                .description(localeMessage.getMessage("alarmList.A"))
//                .modelRef(new ModelRef("string"))
//                .parameterType("header")
//                .required(true)
//                .build();
//        List<Parameter> operationParameters = new ArrayList<>();
//        operationParameters.add(tokenParameter.build());
//        return new Docket(DocumentationType.SWAGGER_2)
//                .groupName("InterfaceManagerPlugAPIGroup")
//                .protocols(new LinkedHashSet<>(Arrays.asList("https", "http")))
//                // .ignoredParameterTypes(Token.class, AuthUser.class)
//                .ignoredParameterTypes(RequestHeader.class)
//                .apiInfo(apiInfo)
//                .select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.interfacemanager.web"))
//                .paths(PathSelectors.any())
//                .build().enable(isEnableds)
//                .securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//                .globalOperationParameters(operationParameters);
//    }
//}
