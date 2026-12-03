//package com.wdkj.plugs.server.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//import com.wdkj.plugs.core.service.ISwaggerConfigurationService;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//
//import com.google.common.base.Function;
//import com.google.common.base.Optional;
//import com.google.common.base.Predicate;
//
//import springfox.documentation.RequestHandler;
//import springfox.documentation.builders.ApiInfoBuilder;
//import springfox.documentation.builders.PathSelectors;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
//
//@EnableSwagger2
//@Configuration
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class ServerPlugConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//
//	// 定义分隔符
//	private static final String splitor = ";";
//
//	/**
//	 * 可以通过变量设置swagger-ui是否显示，比如测试环境可以暴露api文档，生产环境我们就关闭
//	 */
//	@Autowired
//	private ISwaggerConfigurationService swaggerConfigurationService;
//	@Bean
//	public Docket buildServerPlugDocket() {
//		boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-server");
//		return new Docket(DocumentationType.SWAGGER_2).groupName("anpm-plugs-server").apiInfo(new ApiInfoBuilder()
//				// 页面标题
//				.title(localeMessage.getMessage("server.SMP"))
//				// 版本号
//				.version("V2.0.0")
//				// 描述
//				.description(localeMessage.getMessage("server.ADPQPIPUPU")).build()).select()
//				// 为当前包路径.s
//				.apis(basePackage("com.wdkj.plugs.server.web")).paths(PathSelectors.any()).build().enable(isEnableds);
//	}
//
//	public Predicate<RequestHandler> basePackage(final String basePackage) {
//		return input -> declaringClass(input).transform(handlerPackage(basePackage)).or(true);
//	}
//
//	private Function<Class<?>, Boolean> handlerPackage(final String basePackage) {
//		return input -> {
//			// 循环判断匹配
//			for (String strPackage : basePackage.split(splitor)) {
//				boolean isMatch = input.getPackage().getName().startsWith(strPackage);
//				if (isMatch) {
//					return true;
//				}
//			}
//			return false;
//		};
//	}
//
//	@SuppressWarnings("deprecation")
//	private Optional<? extends Class<?>> declaringClass(RequestHandler input) {
//		return Optional.fromNullable(input.declaringClass());
//	}
//}
