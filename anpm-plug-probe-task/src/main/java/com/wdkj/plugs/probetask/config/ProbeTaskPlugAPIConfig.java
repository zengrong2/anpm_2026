//package com.wdkj.plugs.probetask.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.constant.Constants;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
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
//import java.util.*;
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
//public class ProbeTaskPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//
////	@Bean
////	public Docket buildProbeTaskPlugAPI() {
////		return new Docket(DocumentationType.SWAGGER_2).groupName("ProbeTaskPlugAPIGroup").apiInfo(new ApiInfoBuilder()
////				// 页面标题
////				.title("路径分析")
////				// 版本号
////				.version("V2.0.0")
////				// 描述
////				.description("API 描述:<br><br>探针任务策略管理接口<br><br>查询<br>添加<br>修改<br>删除<br>导入<br>导出").build()).select()
////				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.probetask.web")).paths(PathSelectors.any())
////				.build();
////	}
//
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildProbeTaskPlugAPI() {
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-probe-task");
//		ApiInfo apiInfo = new ApiInfoBuilder().title(localeMessage.getMessage("probeTask.DTTMI")).version("V2.0.0")
//				.description(localeMessage.getMessage("backup.AD"))
//				.contact(new Contact("wangqichao", null, "wangqichao@iwangding.com")).build();
//		ParameterBuilder tokenParameter = new ParameterBuilder();
//		tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//				.parameterType("header").required(true).build();
//		List<Parameter> operationParameters = new ArrayList<Parameter>();
//		operationParameters.add(tokenParameter.build());
//		return new Docket(DocumentationType.SWAGGER_2).groupName("ProbeTaskPlugAPIGroup")
//				.protocols(new LinkedHashSet<String>(Arrays.asList("https", "http"))).apiInfo(apiInfo).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.probetask.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds)
//				.securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//				.globalOperationParameters(operationParameters);
//
//	}
//
//
//}
