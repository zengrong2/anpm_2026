package com.wdkj.plugs.server.config;

import java.io.IOException;

import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FreeMarkerConfig
{
//	@Bean
//	public ViewResolver viewResolver()
//	{
//		FreeMarkerViewResolver resolver = new FreeMarkerViewResolver();
//		resolver.setCache(true);
//		resolver.setPrefix("");
//		resolver.setSuffix(".html");
//		resolver.setContentType("text/html; charset=UTF-8");
//		return resolver;
//	}
//
//	@Bean
//	public FreeMarkerConfigurer freemarkerConfig() throws IOException, TemplateException
//	{
//		FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
//		configurer.setTemplateLoaderPaths("classpath:/templates", "classpath:/anpm-plugs-ui");
//		configurer.setDefaultEncoding("UTF-8");
////		// Cannot find template location(s): [classpath:/templates/]
//		return configurer;
//	}

	@Bean
	public WebProperties webProperties() throws IOException
	{
		WebProperties configurer = new WebProperties();
		// Resource resource = new ClassPathResource("anpm-plugs-ui");// bts-plugs-ui
//		List<String> locations = new ArrayList<String>();
//		locations.add("classpath:/anpm-plugs-ui/anpm-plug-login-ui/");
//		String[] files = resource.getFile().list();
//		for (String f : files)
//		{
//			// anpm-plug-login-ui
//			if (!"anpm-plug-login-ui".equals(f))
//			{
//				locations.add("classpath:/anpm-plugs-ui/" + f+"/");
//				System.out.println(f);
//			}
//
//		}
		String[] CLASSPATH_RESOURCE_LOCATIONS =
		{ "classpath:/META-INF/resources/", "classpath:/resources/", "classpath:/static/", "classpath:/public/",
				"classpath:/anpm-plugs-ui/","classpath:/templates/","classpath:/test/" };

//		locations.add("classpath:/public/");
//		locations.add("classpath:/static/");
//		locations.add("classpath:/META-INF/resources/");
//		locations.add("classpath:/resources/");
		// configurer.getResources().setStaticLocations(locations.toArray(new
		// String[0]));
		configurer.getResources().setStaticLocations(CLASSPATH_RESOURCE_LOCATIONS);
		return configurer;
	}

}