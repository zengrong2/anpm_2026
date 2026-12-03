//package com.wdkj.plugs.messagetemplate.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.constant.Constants;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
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
// * 消息模板接口配置类
// *
// * @author WuJuncheng
// * @date 2021/07/19
// */
//@Configuration
//@EnableSwagger2
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class MessageTemplatePlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//    @Autowired
//    private ISwaggerConfigurationService swaggerConfigurationService;
//    @Bean
//    public Docket buildMessageTemplatePlugAPI() {
//        boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-message-template");
//        ApiInfo apiInfo = new ApiInfoBuilder()
//                .title(localeMessage.getMessage("messageTemplate.MessageTemplate"))
//                .version("V2.1.0")
//                .description(localeMessage.getMessage("dashboard.AD"))
//                .contact(new Contact("wujuncheng", null, "wujc@iwangding.com"))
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
//                .groupName("MessageTemplatePlugAPIGroup")
//                .protocols(new LinkedHashSet<>(Arrays.asList("https", "http")))
//                // .ignoredParameterTypes(Token.class, AuthUser.class)
//                .ignoredParameterTypes(RequestHeader.class)
//                .apiInfo(apiInfo)
//                .select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.message.template.web"))
//                .paths(PathSelectors.any())
//                .build().enable(isEnableds)
//                .securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//                .globalOperationParameters(operationParameters);
//    }
//}
