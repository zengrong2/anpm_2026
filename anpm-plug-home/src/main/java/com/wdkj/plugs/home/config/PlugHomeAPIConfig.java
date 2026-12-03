//package com.wdkj.plugs.home.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import java.util.ArrayList;
//import java.util.Collections;
//import java.util.List;
//
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import com.wdkj.plugs.core.constant.Constants;
//
//import springfox.documentation.builders.ApiInfoBuilder;
//import springfox.documentation.builders.ParameterBuilder;
//import springfox.documentation.builders.PathSelectors;
//import springfox.documentation.builders.RequestHandlerSelectors;
//import springfox.documentation.schema.ModelRef;
//import springfox.documentation.service.ApiKey;
//import springfox.documentation.service.Parameter;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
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
//public class PlugHomeAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildPlugHomeAPI() {
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-home");
//		ParameterBuilder tokenParameter = new ParameterBuilder();
//		tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//				.parameterType("header").required(true).build();
//		List<Parameter> operationParameters = new ArrayList<Parameter>();
//		return new Docket(DocumentationType.SWAGGER_2).groupName("PlugHomeAPIGroup").apiInfo(new ApiInfoBuilder()
//				// 页面标题
//				.title(localeMessage.getMessage("home.HomePageInterface"))
//				// 版本号
//				.version("V2.0.0")
//				// 描述
//				.description(localeMessage.getMessage("home.ADAAQNT")).build()).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.home.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds).securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//				.globalOperationParameters(operationParameters);
//	}
//
//}
