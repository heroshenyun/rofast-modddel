package com.rofast.boot.tools;

import lombok.Getter;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

/**
 * A utility class used for get Bean.
 * <br/>
 * This class implements the {@link ApplicationContextAware} interface and adds the {@link Component} annotation to
 * enable spring to scan the bean.
 * <br/>
 * This class provides multiple methods to implement the injection of beans in ordinary java classes
 * and solves the problem that ordinary java classes cannot inject beans using the @Autowired annotation.
 * <br/>
 * For example:
 * <pre>
 *     {@code
 *     var jdbcTemplate  = SpringUtils.getBean(JdbcTemplate.class);
 *     }
 * </pre>
 */
@Component
@SuppressWarnings("unused")
public class SpringUtils implements ApplicationContextAware {

    /**
     * This field represents the context of the Spring container.
     */
    @Getter
    private static ApplicationContext applicationContext;

    /**
     * Implement the setApplicationContext method of the {@link ApplicationContextAware} interface.
     * When the Spring container initializes the SpringUtils Bean, it will automatically call this method and pass the
     * current ApplicationContext object as a parameter.
     *
     * @param applicationContext The current ApplicationContext.
     * @throws BeansException If an error occurs when setting the ApplicationContext.
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        if (SpringUtils.applicationContext == null) {
            SpringUtils.applicationContext = applicationContext;
        }
    }

    /**
     * Obtain the Bean through the name.
     *
     * @param name The bean's name.
     * @return An instance of the bean.
     */
    public static Object getBean(String name) {
        return getApplicationContext().getBean(name);
    }


    /**
     * Obtain the Bean through the type.
     *
     * @param clazz The type of the Bean to be obtained.
     * @param <T>   Generic type, indicating the type of the returned Bean.
     * @return An instance of the bean.
     */
    public static <T> T getBean(Class<T> clazz) {
        return getApplicationContext().getBean(clazz);
    }


    /**
     * This class allows you to obtain a Bean instance based on the name and type of the Bean.
     * This method combines the dual constraints of name and type, making the way of obtaining beans more precise.
     *
     * @param name  The bean's name.
     * @param clazz The type of the Bean to be obtained.
     * @param <T>   Generic type, indicating the type of the returned Bean.
     * @return An instance of the bean.
     */
    public static <T> T getBean(String name, Class<T> clazz) {
        return getApplicationContext().getBean(name, clazz);
    }

    /**
     * Obtain the configuration properties of the Spring application.
     *
     * @param name The property name.
     * @return The property value.
     */
    public static String getProperty(String name) {
        return getApplicationContext().getEnvironment().getProperty(name);
    }

}
