package com.rofast.boot.env.support;

import com.rofast.boot.core.Modddel;

/**
 * This interface is used to define the environment class should implement.
 */
@SuppressWarnings({"rawtypes", "unused"})
public interface IModddelEnvironment {

    /**
     * Register a class.
     *
     * @param clazz The class to register.
     * @param <T>   The type of the class.
     */
    <T extends Modddel> void register(Class<T> clazz);

    /**
     * Get a model instance by class.
     *
     * @param clazz The class of the model.
     * @param <T>   The type of the class.
     * @return The instance of the model.
     */
    <T extends Modddel> T env(Class<T> clazz);

    /**
     * Get a model instance by code.
     *
     * @param modelCode The code of the model.
     * @return The instance of the model.
     */
    Modddel env(String modelCode);

    /**
     * Use i18n.
     *
     * @param languages The languages to use.
     */
    void useI18n(String... languages);

    /**
     * Run after register.
     */
    void runAfterRegister();

    /**
     * Get the implementation of a class.
     *
     * @param clazz The class to get the implementation.
     * @param <T>   The type of the class.
     * @return The implementation of the class.
     */
    <T> T envImpl(Class<T> clazz);

    <T> T envImplOrNull(Class<T> clazz);
}
