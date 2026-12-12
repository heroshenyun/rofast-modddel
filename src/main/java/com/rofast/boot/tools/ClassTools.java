package com.rofast.boot.tools;

import java.io.File;
import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.util.Enumeration;
import java.util.LinkedList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * A utility class used to manipulate class files.
 * <p>
 * This class provides multiple methods for scanning, obtaining and loading class files.
 * <p>
 * Example usage:
 * <pre>
 * {@code
 * var clazzes = new ArrayList<Class>();
 * clazzes.addAll(ClassTools.getList(pack));
 * }
 * </pre>
 */
@SuppressWarnings("rawtypes")
public class ClassTools {

    /**
     * This method checks whether a given package name is included in a package in the list of package names.
     *
     * @param packName The given package name.
     * @param packs    The list of package names.
     * @return Return true if the given package name is included in a package in the list of package names, otherwise
     * return false.
     */
    public static boolean inPack(String packName, List<String> packs) {
        for (var pack : packs) {
            if (packName.startsWith(pack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * This method is to obtain all class objects under the specified package path, whether they are files in the file
     * system or files in the jar package.
     *
     * @param packageName The specified package path.
     * @return The list of all class objects found.
     * @throws IOException        If I/O errors occur.
     * @throws URISyntaxException if this URL is not formatted strictly according to RFC2396 and cannot be converted to a URI.
     */
    
    public static List<Class> getList(String packageName) throws IOException, URISyntaxException {
        List<Class> classList = new LinkedList<>();
        String path = packageName.replace(".", "/");

        Enumeration<URL> elements = getClassLoader().getResources(path);
        while (elements.hasMoreElements()) {
            var element = (URL) elements.nextElement();
            String protocol = element.getProtocol();
            if ("file".equals(protocol)) {
                addClass(classList, element.toURI().getPath(), packageName);
            } else if ("jar".equals(protocol)) {
                JarURLConnection jarURLConnection = (JarURLConnection) element.openConnection();
                JarFile jarFile = jarURLConnection.getJarFile();
                Enumeration<JarEntry> jarEntries = jarFile.entries();

                while (jarEntries.hasMoreElements()) {
                    var jarEntry = (JarEntry) jarEntries.nextElement();
                    String entryName = jarEntry.getName();
                    if (entryName.startsWith(path) && entryName.endsWith(".class")) {
                        String className = entryName.substring(0, entryName.lastIndexOf(".")).replaceAll("/", ".");
                        addClass(classList, className);
                    }
                }
            }
        }
        return classList;

    }

    /**
     * This private method implements loading and adding all the class files under the specified package name to the
     * specified list.
     *
     * @param classList   List of class objects.
     * @param packagePath Package file path.
     * @param packageName The corresponding package name.
     */
    private static void addClass(List<Class> classList, String packagePath, String packageName) {
        try {
            File[] files = (new File(packagePath)).listFiles((f) -> {
                return f.isDirectory() || f.getName().endsWith(".class");
            });
            if (files == null) {
                return;
            }
            for (var file : files) {
                String fileName = file.getName();
                String subPackagePath;
                if (file.isFile()) {
                    subPackagePath = fileName.substring(0, fileName.lastIndexOf("."));
                    if (packageName != null) {
                        subPackagePath = packageName + "." + subPackagePath;
                    }

                    addClass(classList, subPackagePath);
                } else {
                    subPackagePath = fileName;
                    if (packageName != null) {
                        subPackagePath = packagePath + "/" + fileName;
                    }

                    String subPackageName = fileName;
                    if (packageName != null) {
                        subPackageName = packageName + "." + fileName;
                    }

                    addClass(classList, subPackagePath, subPackageName);
                }
            }

        } catch (Exception var11) {
            throw new RuntimeException(var11);
        }
    }

    /**
     * This private method implements loading and adding the class file object before initialized to the specified list.
     *
     * @param classList List of class objects.
     * @param className The path and name of the class to add to the list.
     */
    private static void addClass(List<Class> classList, String className) {
        classList.add(loadClass(className, false));
    }

    /**
     * This method implements the loading of the specified class.
     *
     * @param className     The path and name of the class to loading.
     * @param isInitialized Whether to execute the initialization code.
     * @return The Class object after loading.
     */
    public static Class loadClass(String className, boolean isInitialized) {
        try {
            return Class.forName(className, isInitialized, getClassLoader());
        } catch (ClassNotFoundException var3) {
            throw new RuntimeException(var3);
        }
    }

    /**
     * The method for obtaining the context class loader of the current thread.
     *
     * @return the context class loader of the current thread.
     */
    public static ClassLoader getClassLoader() {
        return Thread.currentThread().getContextClassLoader();
    }

}
