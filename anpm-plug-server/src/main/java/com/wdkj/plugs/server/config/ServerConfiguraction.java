package com.wdkj.plugs.server.config;

import com.wdkj.plugs.core.resolver.AuthUserArgumentResolver;
import com.wdkj.plugs.core.resolver.TokenArgumentResolver;
import com.wdkj.plugs.log.component.LogHandlerInterceptor;
import com.wdkj.plugs.server.component.CustomHandlerInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.*;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class ServerConfiguraction implements WebMvcConfigurer {

	private static final Logger logger = LoggerFactory.getLogger(ServerConfiguraction.class);


	@Bean
	public LogHandlerInterceptor getLogHandlerInterceptor(){
		return new LogHandlerInterceptor();
	}


	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new CustomHandlerInterceptor());
		registry.addInterceptor(getLogHandlerInterceptor());
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> argumentResolvers) 
	{
		argumentResolvers.add(new TokenArgumentResolver());
		argumentResolvers.add(new AuthUserArgumentResolver());
	}


	/**
	 * 
	 * redirect可以改变浏览器地址<br>
	 * forward则不会改变浏览器地址<br>
	 * 
	 * @author wangqc
	 *
	 */
	@Override
	public void addViewControllers(ViewControllerRegistry registry) {
		registry.addViewController("/").setViewName("redirect:/login/index.html");
		registry.addViewController("/singlesign").setViewName("redirect:/singlesign/index.html");
		registry.addViewController("/login").setViewName("redirect:/login/index.html");
		// registry.addViewController("/test").setViewName("redirect:/test/index.html");
		registry.addViewController("/reportpage").setViewName("redirect:/reportpage/index.html");
		registry.addViewController("/userProtocol").setViewName("redirect:/userProtocol/userProtocol.txt");
		registry.addViewController("/privacyPolicy").setViewName("redirect:/privacyPolicy/privacyPolicy.txt");
		try {
			String[] funs = getResource();
			for (String fun : funs) {
				String[] file = fun.split("-");
				if (file.length >= 2) {
					registry.addViewController("/" + file[2]).setViewName("redirect:/" + file[2] + "/index.html");
				}
			}

		} catch (Exception e) {
			logger.error("### addViewControllers error={}", e.getMessage());
		}
		WebMvcConfigurer.super.addViewControllers(registry);
	}

	/**
	 * 资源映射 通过addResourceHandler添加映射路径， 然后通过addResourceLocations来指定路径
	 */
	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {

		// registry.addResourceHandler("/test/**").addResourceLocations("classpath:/test/");
		registry.addResourceHandler("/static/**").addResourceLocations("classpath:/static/");
		registry.addResourceHandler("/anpm-plugs-ui/**").addResourceLocations("classpath:/anpm-plugs-ui/");
		registry.addResourceHandler("/public/**").addResourceLocations("classpath:/public/");
		registry.addResourceHandler("/templates/**").addResourceLocations("classpath:/templates/");
		String userDir = System.getProperty("user.dir").replaceAll("\\\\", "/");
		String reportPath="file:" + userDir + "/static/anpm-plug-reportpage-ui/";
		registry.addResourceHandler("/reportpage/**").addResourceLocations(reportPath).addResourceLocations("classpath:/static/anpm-plug-reportpage-ui/");
		//映射txt文件
		String txtPath="file:" + userDir + "/txtFile/";
		registry.addResourceHandler("/userProtocol/**").addResourceLocations(txtPath).addResourceLocations("classpath:/txtFile/");
		registry.addResourceHandler("/privacyPolicy/**").addResourceLocations(txtPath).addResourceLocations("classpath:/txtFile/");
		try {
			String[] files = getResource();
			for (String f : files) {
				String[] file = f.split("-");
				if (file.length >= 2) {
					String path = "file:" + userDir + "/anpm-plugs-ui/" + f + "/";
					registry.addResourceHandler("/" + file[2] + "/**").addResourceLocations(path)
							.addResourceLocations("classpath:/anpm-plugs-ui/" + f + "/");
					;

					logger.info("addResource={},addResourceLocations={}", "/" + file[2] + "/**", path);
				}
			}

		} catch (Exception e) {
			logger.error("### addResourceHandlers error={}", e.getMessage());
		}

		WebMvcConfigurer.super.addResourceHandlers(registry);
	}
	
//	/**
//	 * 资源映射 通过addResourceHandler添加映射路径， 然后通过addResourceLocations来指定路径
//	 */
//	@Override
//	public void addResourceHandlers(ResourceHandlerRegistry registry) {
//
//		// registry.addResourceHandler("/test/**").addResourceLocations("classpath:/test/");
//		registry.addResourceHandler("/static/**").addResourceLocations("classpath:/static/");
//		registry.addResourceHandler("/anpm-plugs-ui/**").addResourceLocations("classpath:/anpm-plugs-ui/");
//		registry.addResourceHandler("/public/**").addResourceLocations("classpath:/public/");
//		registry.addResourceHandler("/templates/**").addResourceLocations("classpath:/templates/");
//		try {
//			String[] files = getResource();
//			for (String f : files) {
//				String[] file = f.split("-");
//				if (file.length >= 2) {
//					String userDir = System.getProperty("user.dir").replaceAll("\\\\", "/");
//					String path = "file:" + userDir + "/anpm-plugs-ui/" + f + "/";
//					registry.addResourceHandler("/" + file[2] + "/**").addResourceLocations(path)
//							.addResourceLocations("classpath:/anpm-plugs-ui/" + f + "/");
//					;
//
//					logger.info("addResource={},addResourceLocations={}", "/" + file[2] + "/**", path);
//				}
//			}
//
////			String os = System.getProperty("os.name");
//
////			if (os.toLowerCase().startsWith("win"))
////			{ // 如果是Windows系统
////				registry.addResourceHandler("/smallapple/**")
////						// /apple/**表示在磁盘apple目录下的所有资源会被解析为以下的路径
////						.addResourceLocations("file:G:/itemsource/smallapple/") // 媒体资源
////						.addResourceLocations("classpath:/META-INF/resources/"); // swagger2页面
////			} else
////			{ // linux 和mac
////				registry.addResourceHandler("/smallapple/**").addResourceLocations("file:/resources/smallapple/") // 媒体资源
////						.addResourceLocations("classpath:/META-INF/resources/"); // swagger2页面;
////			}
//
//		} catch (Exception e) {
//			logger.error("### addResourceHandlers error={}", e.getMessage());
//		}
//
//		WebMvcConfigurer.super.addResourceHandlers(registry);
//	}
	
	
	

	private String[] getResource() {
		List<String> files = new ArrayList<>();
		try {

			ClassPathResource resource = new ClassPathResource("anpm-plugs-ui");
			for (String f : resource.getFile().list()) {
				files.add(f);
			}

		} catch (Exception e) {
			logger.error("GetResource[ClassPathResource]-anpm-plugs-ui,error={}", e.getMessage());
		}

		try {
			if (files.size() == 0) {
				String path = System.getProperty("user.dir") + File.separator + "anpm-plugs-ui";
				File[] fs = new File(path).listFiles();
				logger.info("GetResource={},path={}", fs, path);
				for (File f2 : fs) {
					files.add(f2.getName());
				}
			}
		} catch (Exception e) {
			logger.error("GetResource[user.dir]-anpm-plugs-ui,error={}", e.getMessage());
		}

		return files.toArray(new String[0]);
	}

	public static void main(String[] args) {
		String path = System.getProperty("user.dir");
		// D:\anpm-202102-workspace\anpm-plug-server===\\\\
		System.out.println(path.replaceAll("\\\\", "/"));
	}

}
