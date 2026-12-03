//package com.wdkj.plugs.taskanalysis.config;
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
//import springfox.documentation.service.ApiKey;
//import springfox.documentation.service.Parameter;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
//
//import java.util.ArrayList;
//import java.util.Collections;
//import java.util.List;
//
///**
// * Description:
// * Created by zoujian ON 2021/4/1.
// */
//@EnableSwagger2
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//@Configuration
//public class PlugTaskAnalysisAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//    @Autowired
//    private ISwaggerConfigurationService swaggerConfigurationService;
//    @Bean
//    public Docket buildPlugTaskAnalysisAPI() {
//        boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-task-analysis");
//        ParameterBuilder tokenParameter = new ParameterBuilder();
//        tokenParameter.name(Constants.TOKEN_ID).description(localeMessage.getMessage("alarmList.A")).modelRef(new ModelRef("string"))
//                .parameterType("header").required(true).build();
//        List<Parameter> operationParameters = new ArrayList<Parameter>();
//        return new Docket(DocumentationType.SWAGGER_2).groupName("PlugTaskAnalysisAPIGroup").apiInfo(new ApiInfoBuilder()
//                // 页面标题
//                .title(localeMessage.getMessage("taskAnalysis.TAI"))
//                // 版本号
//                .version("V2.0.0")
//                // 描述
//                .description(localeMessage.getMessage("nodeQuality.ADQDTM")).build()).select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.taskanalysis.web")).paths(PathSelectors.any())
//                .build().enable(isEnableds).securitySchemes(Collections.singletonList(new ApiKey("BASE_TOKEN", Constants.TOKEN_ID, "pass")))
//                .globalOperationParameters(operationParameters);
//
//    }
//}
