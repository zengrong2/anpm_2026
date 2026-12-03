//package com.wdkj.plugs.pathrun.config;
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
///**
// *
// * @author liupan
// *
// */
//@EnableSwagger2
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//@Configuration
//public class PathRunPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildPathRunPlugAPI() {
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-path-run");
//		ApiInfo apiInfo = new ApiInfoBuilder().title(localeMessage.getMessage("pathRun.PORI")).version("V2.0.0")
//				.description(localeMessage.getMessage("pathRun.ADORIORPLRDTC")
//						+ localeMessage.getMessage("pathRun.RERDTCPLR2TCRER2TC")
//						+ localeMessage.getMessage("pathRun.SARILT9SEAGRILT9I"))
//				.contact(new Contact("wangqichao", null, "wangqichao@iwangding.com")).build();
//		ParameterBuilder tokenParameter = new ParameterBuilder();
//		tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//				.parameterType("header").required(true).build();
//		List<Parameter> operationParameters = new ArrayList<Parameter>();
//		operationParameters.add(tokenParameter.build());
//		return new Docket(DocumentationType.SWAGGER_2).groupName("PathRunPlugAPIGroup")
//				.protocols(new LinkedHashSet<String>(Arrays.asList("https", "http"))).apiInfo(apiInfo).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.pathrun.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds)
//				.securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//				.globalOperationParameters(operationParameters);
//	}
//
//}
