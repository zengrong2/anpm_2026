//package com.wdkj.plugs.rphealthy.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.constant.Constants;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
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
///**
// * 
// * @author zj
// *
// */
//@EnableSwagger2
//@Configuration
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class PlugSnmpHealthAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildPlugSnmpHealthAPI() {
////		ParameterBuilder tokenParameter = new ParameterBuilder();
////		tokenParameter.name(Constants.TOKEN_ID).description("认证/令牌（ID）").modelRef(new ModelRef("string"))
////				.parameterType("header").required(true).build();
////		List<Parameter> operationParameters = new ArrayList<Parameter>();
////		return new Docket(DocumentationType.SWAGGER_2).groupName("PlugSnmpHealthAPIGroup").apiInfo(new ApiInfoBuilder()
////				// 页面标题
////				.title("中继健康档案接口")
////				// 版本号
////				.version("V2.2.0")
////				// 描述
////				.description("API 描述:<br>查询<br>导出").build()).select()
////				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.rphealthy.web")).paths(PathSelectors.any())
////				.build().securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
////				.globalOperationParameters(operationParameters);
////	}
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-rp-healthy");
//		ApiInfo apiInfo = new ApiInfoBuilder().title(localeMessage.getMessage("rpHealthy.RHRI")).version("V2.0.0")
//				.description(localeMessage.getMessage("backup.AD"))
//				.contact(new Contact("wangqichao", null, "wangqichao@iwangding.com")).build();
//		ParameterBuilder tokenParameter = new ParameterBuilder();
//		tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//				.parameterType("header").required(true).build();
//		List<Parameter> operationParameters = new ArrayList<Parameter>();
//		operationParameters.add(tokenParameter.build());
//		return new Docket(DocumentationType.SWAGGER_2).groupName("PlugSnmpHealthAPIGroup")
//				.protocols(new LinkedHashSet<String>(Arrays.asList("https", "http"))).apiInfo(apiInfo).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.rphealthy.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds)
//				.securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//				.globalOperationParameters(operationParameters);
//	}
//}
