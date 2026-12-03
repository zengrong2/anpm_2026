//package com.wdkj.plugs.alarm.list.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import java.util.ArrayList;
//import java.util.Arrays;
//import java.util.Collections;
//import java.util.LinkedHashSet;
//import java.util.List;
//
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.web.bind.annotation.RequestHeader;
//
//import com.wdkj.plugs.core.constant.Constants;
//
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
//@Configuration
//@EnableSwagger2
////@Profile({"dev", "test"})
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//public class AlarmlistPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//
//	@Bean
//    public Docket buildAlarmlistPlugAPI() {
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-alarm-list");
//        ApiInfo apiInfo = new ApiInfoBuilder()
//                .title(localeMessage.getMessage("alarmList.FaultList"))
//                .version("V2.0.0")
//                .description(localeMessage.getMessage("alarmList.AD"))
//                .contact(new Contact("luosh", null, "luosh@iwangding.com"))
//                .build();
//        ParameterBuilder tokenParameter = new ParameterBuilder();
//        tokenParameter.name(Constants.TOKEN_ID)
//		        .description(localeMessage.getMessage("alarmList.A"))
//		        .modelRef(new ModelRef("string"))
//		        .parameterType("header")
//		        .required(true)
//		        .build();
//        List<Parameter> operationParameters = new ArrayList<Parameter>();
//        operationParameters.add(tokenParameter.build());
//        return new Docket(DocumentationType.SWAGGER_2)
//        		.groupName("AlarmListPlugAPIGroup")
//        		.protocols(new LinkedHashSet<String>(Arrays.asList("https", "http")))
//        		// .ignoredParameterTypes(Token.class, AuthUser.class)
//        		.ignoredParameterTypes(RequestHeader.class)
//                .apiInfo(apiInfo)
//                .select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.alarm.list.web"))
//                .paths(PathSelectors.any())
//                .build().enable(isEnableds)
//                .securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//                .globalOperationParameters(operationParameters);
//    }
//
//}
