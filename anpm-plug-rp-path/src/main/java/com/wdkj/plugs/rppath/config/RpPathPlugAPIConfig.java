//package com.wdkj.plugs.rppath.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import springfox.documentation.builders.ParameterBuilder;
//import springfox.documentation.builders.PathSelectors;
//import springfox.documentation.builders.RequestHandlerSelectors;
//import springfox.documentation.schema.ModelRef;
//import springfox.documentation.service.Parameter;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
//
//import java.util.ArrayList;
//import java.util.List;
//
///**
// *
// * @author liupan
// *
// */
//@EnableSwagger2
//@Configuration
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class RpPathPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildRpPathPlugAPI() {
//		/*return new Docket(DocumentationType.SWAGGER_2).groupName("RpPathAPIGroup").apiInfo(new ApiInfoBuilder()
//				// 页面标题
//				.title(localeMessage.getMessage("rpPath.RelayAnalysis"))
//				// 版本号
//				.version("V2.0.0")
//				// 描述
//				.description(localeMessage.getMessage("rpPath.ADLMIDIOTC")).build()).select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.rppath.web")).paths(PathSelectors.any())
//				.build();
//	}*/
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-rp-path");
//		ParameterBuilder ticketPar = new ParameterBuilder();
//		List<Parameter> pars = new ArrayList<Parameter>();
//		ticketPar.name("tokenId").description("tokenId")
//				.modelRef(new ModelRef("string")).parameterType("header")
//				.required(false).build(); //header中的ticket参数非必填，传空也可以
//		pars.add(ticketPar.build());    //根据每个方法名也知道当前方法在设置什么
//
//		return new Docket(DocumentationType.SWAGGER_2)
//				.groupName("RppathAPIGroup")
//				.select()
//				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.rppath.web")).paths(PathSelectors.any())
//				.build().enable(isEnableds)
//				.globalOperationParameters(pars);
////				.apiInfo(apiInfo());
//
//
////		return new Docket(DocumentationType.SWAGGER_2).groupName("RpMangerAPIGroup").apiInfo(new ApiInfoBuilder()
////				// 页面标题
////				.title("中继信息管理")
////				// 版本号
////				.version("V2.0.0")
////				// 描述
////				.description("API 描述:<br><br>中继信息管理<br>").build()).select()
////				.apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.rpmanger.web")).paths(PathSelectors.any())
////				.build();
//	}
//
//	/*ApiInfo apiInfo() {
//
//		return new ApiInfoBuilder()
//				// 页面标题
//				.title(localeMessage.getMessage("rpManger.RIM"))
//				// 版本号
//				.version("V2.0.0")
//				// 描述
//				.description(localeMessage.getMessage("rpManger.ADIM")).build();
//	}*/
//
//}
