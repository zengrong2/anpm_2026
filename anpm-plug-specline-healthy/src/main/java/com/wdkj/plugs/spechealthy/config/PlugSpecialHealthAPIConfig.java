//package com.wdkj.plugs.spechealthy.config;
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
//public class PlugSpecialHealthAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildPlugSpecialHealthAPI() {
////		return new Docket(DocumentationType.SWAGGER_2).groupName("PlugSpecialHealthAPIGroup").apiInfo(new ApiInfoBuilder()
////				// 页面标题
////				.title("中继质差分析接口")
////				// 版本号
////				.version("V2.0.0")
////				// 描述
////				.description("API 描述:<br>查询专线运营商无责优良率、可用率<br>查询专线指标列表<br>查询专线可用率和优良率趋势图<br>导出专线列表数据").build()).select()
////				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.spechealthy.web")).paths(PathSelectors.any())
////				.build();
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-specline-healthy");
//		         ApiInfo apiInfo = new ApiInfoBuilder().title(localeMessage.getMessage("speclineHealthy.DHR")).version("V2.0.0")
//				.description(localeMessage.getMessage("backup.AD"))
//				.contact(new Contact("wangqichao", null, "wangqichao@iwangding.com")).build();
//		        ParameterBuilder tokenParameter = new ParameterBuilder();
//		        tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//				.parameterType("header").required(true).build();
//		        List<Parameter> operationParameters = new ArrayList<Parameter>();
//		        operationParameters.add(tokenParameter.build());
//		         return new Docket(DocumentationType.SWAGGER_2).groupName("SpecialHealthPlugAPIGroup")
//				.protocols(new LinkedHashSet<String>(Arrays.asList("https", "http"))).apiInfo(apiInfo).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.spechealthy.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds)
//				.securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//				.globalOperationParameters(operationParameters);
//	}
//
//}
