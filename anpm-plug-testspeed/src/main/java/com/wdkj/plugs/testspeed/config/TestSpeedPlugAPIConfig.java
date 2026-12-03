//package com.wdkj.plugs.testspeed.config;
//
//import com.wdkj.plugs.core.i18n.LocaleMessage;
//
//import java.util.ArrayList;
//import java.util.List;
//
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
//import springfox.documentation.service.Parameter;
//import springfox.documentation.spi.DocumentationType;
//import springfox.documentation.spring.web.plugins.Docket;
//import springfox.documentation.swagger2.annotations.EnableSwagger2;
//
///**
// * @author wangqc
// */
//@EnableSwagger2
//@Configuration
//@ConditionalOnProperty(name = "swagger.enabled", havingValue = "true")
//
//public class TestSpeedPlugAPIConfig {
//	@Autowired
//	private LocaleMessage localeMessage;
//    @Autowired
//    private ISwaggerConfigurationService swaggerConfigurationService;
//    @Bean
//    public Docket buildTestSpeedPlugAPI() {
//        boolean isEnableds = swaggerConfigurationService.getSwaggerConfigurationByName("anpm-plug-testspeed");
//        ParameterBuilder ticketPar = new ParameterBuilder();
//        List<Parameter> pars = new ArrayList<Parameter>();
//        ticketPar.name("tokenId").description("tokenId")
//                .modelRef(new ModelRef("string")).parameterType("header")
//                .required(false).build(); //header中的ticket参数非必填，传空也可以
//        pars.add(ticketPar.build());    //根据每个方法名也知道当前方法在设置什么
//
//        return new Docket(DocumentationType.SWAGGER_2)
//                .groupName(localeMessage.getMessage("testspeed.OnlineSpeedTest"))
//                .select()
//                .apis(RequestHandlerSelectors.basePackage("com.wdkj.plugs.testspeed.web")).paths(PathSelectors.any())
//                .build().enable(isEnableds)
//                .globalOperationParameters(pars)
//                .apiInfo(apiInfo());
//
//    }
//
//    ApiInfo apiInfo() {
//        return new ApiInfoBuilder()
//                // 页面标题
//                .title(localeMessage.getMessage("testspeed.OnlineSpeedTest"))
//                // 版本号
//                .version("V2.2.0")
//                // 描述
//                .description(localeMessage.getMessage("testspeed.ADSS")).build();
//    }
//
//
//}
