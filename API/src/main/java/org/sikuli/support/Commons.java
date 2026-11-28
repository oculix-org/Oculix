/*
 * Copyright (c) 2010-2021, sikuli.org, sikulix.com - MIT license
 */

package org.sikuli.support;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.opencv.core.*;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import org.sikuli.basics.Debug;
import org.sikuli.basics.HotkeyManager;
import org.sikuli.basics.Settings;
import org.sikuli.script.*;
import org.sikuli.support.devices.HelpDevice;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.awt.image.WritableRaster;
import java.io.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.*;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class Commons {

  public static final int FILE_NOT_FOUND = 256;
  public static final int NOT_SUPPORTED = 257;

  //<editor-fold desc="00 static">
  private static String sxVersion;

  private static String sxVersionLong;
  private static String sxVersionShort;
  private static String sxBuild;
  private static String sxBuildStamp;

  private static String sxversionoctachorix;
  private static String sxversionapertix;
  private static String sxversionlegerix;

  private static String sxversionjython;
  private static String sxversionjruby;

  private static final String osName = System.getProperty("os.name").toLowerCase();
  private static final String osVersion = System.getProperty("os.version").toLowerCase();
  private static final String osArch = System.getProperty("os.arch").toLowerCase();

  private static final String sxTempDir = System.getProperty("java.io.tmpdir");
  private static File sxTempFolder = null;

  private static long startMoment;

  private static void log(int level, String message, Object... args) {
    Debug.logx(level, "RunTime:" + message, args);
  }

  private static void logp(String message, Object... args) {
    Debug.logx(-3, message, args);
  }

  private static void logp(int level, String message, Object... args) {
    if (level <= Debug.getDebugLevel()) {
      logp(message, args);
    }
  }

  private static final String osNameSysProp = System.getProperty("os.name");
  private static final String osVersionSysProp = System.getProperty("os.version");
  private static final String os = osNameSysProp.toLowerCase();
  //private static final String osVersion = osVersionSysProp;
  //private static String osName = "NotKnown";
  private static String sysName = "NotKnown";
  public static boolean runningJar = true;
  public static boolean runningInProject = false;
  public static boolean runningWindows = false;
  public static boolean runningMac = false;
  public static boolean runningLinux = false;
  public static String linuxDistro = "???LINUX???";
  public static final String fpContent = "sikulixcontent";

  public static String NL = "\n";

  private static boolean libOpenCVloaded = false;

  static {
    startMoment = new Date().getTime();

    if (os.startsWith("windows")) {
      sysName = "windows";
      runningWindows = true;
      NL = "\r\n";
    } else if (os.startsWith("mac")) {
      sysName = "mac";
      runningMac = true;
    } else if (os.startsWith("linux")) {
      sysName = "linux";
      runningLinux = true;
    } else {
      // Presume Unix -- pretend to be Linux
      sysName = os;
      runningLinux = true;
      linuxDistro = osNameSysProp;
    }

    if (!System.getProperty("os.arch").contains("64")) {
      throw new SikuliXception("SikuliX fatal Error: System must be 64-Bit");
    }

    if (!"64".equals(System.getProperty("sun.arch.data.model"))) {
      throw new SikuliXception("SikuliX fatal Error: Java must be 64-Bit");
    }

    if (runningArm64()) {
      startLog(3, "[OculiX] Running on ARM64/Apple Silicon (" + osArch + ")");
      startLog(3, "[OculiX] Native library path: " + getNativeLibDir());
    }

    // Linux Wayland-strict runtime warning. java.awt.Robot captures return a
    // black image (JDK-8269245) and xdotool / Robot input events are silently
    // dropped (JDK-8280983 / Project Wakefield). Both fail without raising
    // an exception, which is worse than a crash — the user sees nothing.
    // Turn the silence into an audible signal. Tracked in #299 (capture) and
    // #417 (input); root fix planned in Epic #442.
    if (runningLinux) {
      String sessionType = System.getenv("XDG_SESSION_TYPE");
      if ("wayland".equalsIgnoreCase(sessionType)) {
        startLog(3, "[OculiX] WARNING: XDG_SESSION_TYPE=wayland detected");
        startLog(3, "[OculiX]   java.awt.Robot screen captures will return a BLACK image");
        startLog(3, "[OculiX]   xdotool / Robot input events are SILENTLY DROPPED");
        startLog(3, "[OculiX]   tracked in issues #299 (capture) and #417 (input)");
        startLog(3, "[OculiX]   workaround: log out and select 'Ubuntu on Xorg' at login");
        startLog(3, "[OculiX]   (note: Xorg session removed in Ubuntu 25.10+, only 24.04 LTS still ships it)");
      }
    }

    Properties sxProps = new Properties();
    String svf = "/Settings/sikulixversion.txt";
    try {
      InputStream is;
      is = Commons.class.getResourceAsStream(svf);
      if (is == null) {
        String msg = String.format("SikuliX fatal Error: not found on classpath: %s", svf);
        throw new SikuliXception(msg);
      }
      sxProps.load(is);
      is.close();
    } catch (IOException e) {
      String msg = String.format("SikuliX fatal Error: load did not work: %s (%s)", svf, e.getMessage());
      throw new SikuliXception(msg);
    }
    //    sikulixvproject=2.0.0....
    sxVersion = sxProps.getProperty("sikulixvproject");
    //    sikulixbuild=2019-10-17_09:58
    sxBuild = sxProps.getProperty("sikulixbuild");
    sxBuildStamp = sxBuild
        .replace("_", "").replace("-", "").replace(":", "")
        .substring(0, 12);

    sxVersionLong = sxVersion + String.format("-%s", sxBuildStamp);
    sxVersionShort = sxVersion.replace("-SNAPSHOT", "");

    sxversionoctachorix = sxProps.getProperty("versionoctachorix");
    sxversionapertix = sxProps.getProperty("versionapertixopencv");
    sxversionlegerix = sxProps.getProperty("versionlegerix");

    sxversionjython = sxProps.getProperty("versionjython");
    sxversionjruby = sxProps.getProperty("versionjruby");

    cleanStaleTempDirs();

    // Load OpenCV native library eagerly when Commons is initialized.
    // Any class (Pattern, ScreenImage, PatternValidator, Finder, ...) that calls
    // Commons.makeMat() / Commons.getNewMat() or creates new Mat() directly will
    // then be safe, regardless of whether the Finder -> FindInput2 -> Finder2
    // static-init chain has been triggered yet. Fixes UnsatisfiedLinkError on
    // first new Mat() from non-Finder call paths (e.g. Pattern.patternMask field init).
    loadOpenCV();
  }

  public static void init() {
  }

  public static double getSinceStart() {
    return (new Date().getTime() - startMoment) / 1000.0;
  }
  //</editor-fold>

  //<editor-fold desc="01 logging">
  public static void info(String msg, Object... args) {
    if (Debug.isGlobalDebug()) {
      System.out.printf("[SXINFO] " + msg + "%n", args);
    }
  }

  public static void error(String msg, Object... args) {
    System.out.printf("[SXERROR] " + msg + "%n", args);
  }

  public static boolean isDebug() {
    return debug;
  }

  public static void startDebug() {
    debug = true;
  }

  public static void stopDebug() {
    debug = true;
  }

  private static boolean debug = false;

  public static void debug(String msg, Object... args) {
    if (isDebug() || Debug.isGlobalDebug()) {
      System.out.printf("[SXDEBUG] " + msg + "%n", args);
    }
  }

  public static boolean isTrace() {
    return trace;
  }

  public static void startTrace() {
    trace = true;
  }

  public static void stopTrace() {
    trace = false;
  }

  private static boolean trace = false;

  public static void trace(String msg, Object... args) {
    if (isTrace()) {
      StackTraceElement stackTrace = Thread.currentThread().getStackTrace()[2];
      String className = stackTrace.getFileName().replace(".java", "");
      String methodName = stackTrace.getMethodName();
      int lineNumber = stackTrace.getLineNumber();
      System.out.print(String.format("[%d->%s::%s] ", lineNumber, className, methodName));
      String out = String.format(msg, args);
      out = out.replace("\n\n", "\n");
      out = out.replace("\n\n", "\n");
      System.out.println(out);
    }
  }

  public static String enter(String method, String parameter, Object... args) {
    String parms = String.format(parameter, args);
    if (isTrace()) {
      System.out.println("[TRACE Commons] enter: " + method + "(" + parms + ")");
    }
    return "parameter(" + parms.replace("%", "%%") + ")";
  }

  public static void exit(String method, String returns, Object... args) {
    if (isTrace()) {
      System.out.printf("[TRACE Commons] exit: " + method + ": " + returns + "%n", args);
    }
  }

  private static volatile java.util.function.Consumer<String> startLogObserver = null;

  /**
   * Lets one listener read every start-up line as it is written, before the debug level and the
   * quiet flag decide whether it is printed; the IDE splash shows them. Null removes the listener.
   *
   * @param observer receives the formatted message, without the [DEBUG STARTUP] prefix
   */
  public static void observeStartLog(java.util.function.Consumer<String> observer) {
    startLogObserver = observer;
  }

  /**
   * Writes one line of the start-up log: level 3 always, lower levels only with global debug,
   * nothing when quiet. The line also goes to the observer set by {@link #observeStartLog}.
   *
   * @param level 1 or 2 need global debug, 3 is always printed
   * @param msg   format string
   * @param args  its arguments
   */
  public static void startLog(int level, String msg, Object... args) {
    String line = String.format(msg, args);
    java.util.function.Consumer<String> observer = startLogObserver;
    if (observer != null) {
      observer.accept(line);
    }
    if (level < 3) {
      if (!Debug.isGlobalDebug()) {
        return;
      }
    }
    if (Debug.isBeQuiet()) {
      return;
    }
    System.out.println("[DEBUG STARTUP] " + line);
  }
  //</editor-fold>

  //<editor-fold desc="02 startup / terminate">
  private static Class startClass = null;

  public static Class getStartClass() {
    return startClass;
  }

  public static void setStartClass(Class startClass) {
    String caller = Thread.currentThread().getStackTrace()[2].getClassName();
    if (caller.startsWith("org.sikuli.ide.Sikulix")) {
      Commons.startClass = startClass;
    } else {
      error("FATAL: setStartClass: not allowed from: %s", caller);
      System.exit(-1);
    }
  }

  public static boolean isRunningFromJar() {
    return getMainClassLocation().getAbsolutePath().endsWith(".jar");
  }

  public static File getMainClassLocation() {
    return getClassLocation(getStartClass());
  }

  public static File getClassLocation(Class theClass) {
    File jarFile = null;
    String jarName = "notKnown";
    CodeSource codeSrc = theClass.getProtectionDomain().getCodeSource();
    if (codeSrc != null && codeSrc.getLocation() != null) {
      try {
        jarName = codeSrc.getLocation().getPath();
        jarName = URLDecoder.decode(jarName, "utf8");
      } catch (UnsupportedEncodingException e) {
        error("URLDecoder: not possible: %s", jarName);
        System.exit(1);
      }
      jarFile = new File(jarName);
    }
    return jarFile;
  }

  static boolean jythonReady = false;

  public static boolean isJythonReady() {
    return jythonReady;
  }

  public static void setJythonReady() {
    Commons.jythonReady = true;
  }

  public static void terminate() {
    terminate(0, "");
  }

  public static void terminate(int retval, String message, Object... args) {
    String outMsg = String.format(message, args);
    if (retval < 999) {
      if (!outMsg.isEmpty()) {
        System.out.println("TERMINATING: " + outMsg);
      }
      cleanUp();
      System.exit(retval);
    }
    System.out.println("FATAL ERROR: " + outMsg);
    throw new SikuliXception(String.format("FATAL: " + outMsg));
  }

  public static void cleanUp() {
    HotkeyManager.reset(true);
    HelpDevice.stopAll();
  }

  public static void cleanUpAfterScript() {
    HotkeyManager.reset(false);
    HelpDevice.stopAll();
  }
  //</editor-fold>

  //<editor-fold desc="05 standard directories">
  public static File setTempFolder() {
    if (null == sxTempFolder) {
      sxTempFolder = new File(sxTempDir);
    }
    return sxTempFolder;
  }

  public static File setTempFolder(File folder) {
    sxTempFolder = folder;
    sxTempFolder.mkdirs();
    return sxTempFolder;
  }

  public static File getTempFolder() {
    return sxTempFolder;
  }

  public static File getIDETemp() {
    return fIDETemp;
  }

  public static void setIDETemp(File ideTemp) {
    Commons.fIDETemp = ideTemp;
  }

  private static File fIDETemp = null;

  public static File getAppDataPath() {
    if (null == appDataPath) {
      if (runningWindows()) {
        String appPath = System.getenv("APPDATA");
        if (appPath != null && !appPath.isEmpty()) {
          appDataPath = new File(new File(appPath), "Sikulix");
        }
      } else if (runningMac()) {
        appDataPath = new File(new File(getUserHome(), "Library/Application Support"), "Sikulix");
      } else {
        appDataPath = new File(getUserHome(), ".Sikulix");
      }
      if (appDataPath != null && !appDataPath.exists()) {
        appDataPath.mkdirs();
      }
      if (appDataPath == null || !appDataPath.exists()) {
        appDataPath = new File(getUserHome(), "SikulixAppData");
        Debug.error("Commons.getAppDataPath: standard place not possible - using: %s", appDataPath);
      }
    }
    return appDataPath;
  }

  public static File setAppDataPath(String givenAppPath) {
    appDataPath = new File(givenAppPath);
    if (!appDataPath.isAbsolute()) {
      appDataPath = new File(getUserHome(), givenAppPath);
      appDataPath.mkdirs();
      if (!appDataPath.exists()) {
        terminate(999, "Commons: setAppDataPath: %s (%s)", givenAppPath, "not created");
      }
    }
    return appDataPath;
  }

  public static File resetAppDataPath() {
    appDataPath = null;
    return getAppDataPath();
  }

  private static File appDataPath = null;

  public static File getAppDataStore() {
    File sikulixStore = new File(getAppDataPath(), "SikulixStore");
    if (!sikulixStore.exists()) {
      sikulixStore.mkdirs();
    }
    return sikulixStore;
  }

  public static File getUserHome() {
    String userHomePath = "Env not valid";
    if (userHome == null) {
      userHomePath = System.getProperty("user.home");
      if (userHomePath != null && !userHomePath.isEmpty()) {
        userHome = new File(userHomePath);
        if (!userHome.isAbsolute() && !userHome.isDirectory()) {
          userHome = null;
        }
      }
    }
    if (userHome == null) {
      Debug.error("Commons.getUserHome: env: user.home not valid: %s (trying work-dir)", userHomePath);
      userHome = getWorkDir();
    }
    return userHome;
  }

  private static File userHome = null;

  public static File getWorkDir() {
    String workDirPath = "Env not valid";
    if (workDir == null) {
      workDirPath = System.getProperty("user.dir");
      if (workDirPath != null && !workDirPath.isEmpty()) {
        workDir = new File(workDirPath);
        if (!workDir.isAbsolute() && !workDir.isDirectory()) {
          workDir = null;
        }
      }
    }
    if (workDir == null) {
      Debug.error("Commons.getWorkDir: env: user.dir not valid: %s (exiting)", workDirPath);
      //TODO System.exit
      System.exit(-1);
    }
    return workDir;
  }

  public static File setWorkDir(Object path) {
    File file = getWorkDir();
    if (path instanceof String) {
      file = new File((String) path);
      if (!file.exists()) {
        file = new File(getWorkDir(), (String) path);
      }
    } else if (path instanceof File) {
      file = (File) path;
    }
    if (!file.exists()) {
      file = getWorkDir();
    }
    workDir = file;
    return workDir;
  }

  private static File workDir = null;

  public static File getLibsFolder() {
    return new File(getAppDataPath(), "SikulixLibs");
  }

  private static final String libFolder = "Lib";

  public static File getLibFolder() {
    return new File(getAppDataPath(), libFolder);
  }

  public static File getExtensionsFolder() {
    return new File(getAppDataPath(), "Extensions");
  }
  //</editor-fold>

  //<editor-fold desc="06 version infos">
  private static final String SYSWIN = "windows";
  private static final String SYSMAC = "mac";
  private static final String SYSLUX = "linux";

  public static String getSysName() {
    return runningWindows() ? SYSWIN : (runningMac() ? SYSMAC : SYSLUX);
  }

  public static boolean runningWindows() {
    return osName.startsWith(SYSWIN);
  }

  public static boolean runningMac() {
    return osName.startsWith(SYSMAC);
  }

  public static boolean runningLinux() {
    return !runningMac() && !runningWindows();
  }

  /**
   * Check if running on ARM64/aarch64 architecture (e.g. Apple Silicon M1/M2/M3).
   */
  public static boolean runningArm64() {
    return osArch.equals("aarch64") || osArch.equals("arm64");
  }

  /**
   * Get the normalized architecture name for native library paths.
   * Returns "aarch64" for ARM64 systems, "x86-64" for x86-64 systems.
   */
  public static String getArchName() {
    return runningArm64() ? "aarch64" : "x86-64";
  }

  /**
   * Get the native library resource path prefix for the current platform,
   * following JNA naming conventions used by Apertix:
   * "darwin" (macOS x86-64), "darwin-aarch64" (macOS M1),
   * "linux-x86-64", "linux-aarch64",
   * "win32-x86-64", "win32-x86"
   */
  public static String getNativeLibDir() {
    if (runningMac()) {
      return runningArm64() ? "darwin-aarch64" : "darwin";
    } else if (runningWindows()) {
      return "win32-x86-64";
    } else {
      return runningArm64() ? "linux-aarch64" : "linux-x86-64";
    }
  }

  public static String getSXVersion() {
    return sxVersion;
  }

  public static String getSXVersionIDE() {
    return "SikulixIDE-" + sxVersion;
  }

  public static String getSXVersionAPI() {
    return "SikulixAPI-" + sxVersion;
  }

  public static String getSXVersionLong() {
    return sxVersionLong;
  }

  public static String getSXVersionShort() {
    return sxVersionShort;
  }

  public static String getSxBuildStamp() {
    return sxBuildStamp;
  }

  public static String getSXVersionOctachorix() {
    return sxversionoctachorix;
  }

  public static String getSXVersionLegerix() {
    return sxversionlegerix;
  }

  public static String getSXVersionApertix() {
    return sxversionapertix;
  }

  public static String getSXVersionJython() {
    return sxversionjython;
  }

  public static String getSXVersionJRuby() {
    return sxversionjruby;
  }

  public static boolean hasVersionFile(File folder) {
    String[] resourceList = folder.list((dir, name) -> name.contains("_MadeForSikuliX"));
    String libVersion = "";
    String libStamp = "";
    if (resourceList.length > 0) {
      Matcher matcher = Pattern.compile("(.*?)_(.*?)_MadeForSikuliX.*?txt").matcher(resourceList[0]);
      if (matcher.find()) {
        libVersion = matcher.group(1);
        libStamp = matcher.group(2);
      }
    }
    return !libVersion.isEmpty() && libVersion.equals(getSXVersionShort()) &&
        libStamp.length() == Commons.getSxBuildStamp().length()
        && 0 == libStamp.compareTo(Commons.getSxBuildStamp());
  }

  public static void makeVersionFile(File folder) {
    String libToken = String.format("%s_%s_MadeForSikuliX64%s.txt",
        Commons.getSXVersionShort(), Commons.getSxBuildStamp(),
        Commons.runningMac() ? "M" : (Commons.runningWindows() ? "W" : "L"));
    FileManager.writeStringToFile("*** Do not delete this file ***\n", new File(folder, libToken));
  }

  public static String getOSName() {
    return osName;
  }

  public static String getOSVersion() {
    return osVersion;
  }

  public static String getOSInfo() {
    if (runningWindows()) return "Windows " + osVersion;
    if (runningMac()) return "macOS " + osVersion;
    return System.getProperty("os.name") + " " + osVersion;
  }

  public static int getJavaVersion() {
    String vJava = System.getProperty("java.specification.version");
    int nJava;
    if (vJava.startsWith("1.")) {
      nJava = Integer.parseInt(vJava.substring(2));
    } else {
      nJava = Integer.parseInt(vJava);
    }
    return nJava;
  }

  public static String getJavaInfo() {
    return System.getProperty("java.vendor") + " " + System.getProperty("java.runtime.version");
  }

  public static boolean isJava8() {
    return 8 == getJavaVersion();
  }

  public static String getSystemInfo() {
    return String.format("%s/%s/Java %s", getSXVersionLong(), getOSInfo(), Commons.getJavaVersion());
  }

  public void getStatus() {
    System.out.println("***** System Information Dump *****");
    System.out.println(String.format("*** SystemInfo\n%s", getSystemInfo()));
    System.getProperties().list(System.out);
    System.out.println("*** System Environment");
    for (String key : System.getenv().keySet()) {
      System.out.println(String.format("%s = %s", key, System.getenv(key)));
    }
    System.out.println("*** Java Class Path");
    URLClassLoader sysLoader = (URLClassLoader) ClassLoader.getSystemClassLoader();
    URL[] urls = sysLoader.getURLs();
    for (int i = 0; i < urls.length; i++) {
      System.out.println(String.format("%d: %s", i, urls[i]));
    }
    System.out.println("***** System Information Dump ***** end *****");
  }
  //</editor-fold>

  //<editor-fold desc="07 Java System Properties">
  public static boolean hasSysProp(String prop) {
    return null != System.getProperty(prop);
  }

  public static String getSysProp(String prop) {
    if (hasSysProp(prop)) {
      return System.getProperty(prop);
    }
    return "";
  }

  /**
   * print the current java system properties key-value pairs sorted by key
   */
  public static void dumpSysProps() {
    dumpSysProps(null);
  }

  /**
   * print the current java system properties key-value pairs sorted by key but only keys containing filter
   *
   * @param filter the filter string
   */
  public static void dumpSysProps(String filter) {
    ArrayList<String> propsKeys = getSysProps(filter);
    Integer eLen = 0;
    for (String prop : propsKeys) {
      if (prop.length() > eLen) {
        eLen = prop.length();
      }
    }
    String form = "%-" + eLen.toString() + "s = %s";
    info("***** system properties (%s)", filter.isEmpty() ? "all" : filter);
    for (String prop : propsKeys) {
      info(form, prop, System.getProperty(prop));
    }
  }

  public static ArrayList<String> getSysProps(String filter) {
    filter = filter == null ? "" : filter;
    Properties sysProps = System.getProperties();
    ArrayList<String> keysProps = new ArrayList<String>();
    for (Object entry : sysProps.keySet()) {
      String sEntry = (String) entry;
      if (filter.isEmpty() || !filter.isEmpty() && sEntry.startsWith(filter)) {
        keysProps.add(sEntry);
      }
    }
    Collections.sort(keysProps);
    return keysProps;
  }


  //</editor-fold>

  //<editor-fold defaultstate="collapsed" desc="12 classpath handling">
  private static List<URL> classPathActual = new ArrayList<>();
  private static List<String> classPathList = new ArrayList<>();

  private static void storeClassPath() {
      String separator = File.pathSeparator;
      String cp = System.getProperty("java.class.path");
      classPathList = Arrays.asList(cp.split(separator));
  }

  /**
   * print the current classpath entries to sysout
   */
  public static void dumpClassPath() {
    dumpClassPath(null);
  }

  /**
   * print the current classpath entries to sysout whose path name contain the given string
   *
   * @param filter the fileter string
   */
  public static void dumpClassPath(String filter) {
    filter = filter == null ? "" : filter;
    logp("*** classpath dump %s", filter);
    storeClassPath();
    filter = filter.toUpperCase();
    int n = 0;
    for (String sEntry : classPathList) {
      if (!filter.isEmpty()) {
        if (!sEntry.toUpperCase().contains(filter)) {
          n++;
          continue;
        }
      }
      logp("%3d: %s", n, sEntry);
      n++;
    }
    logp("*** classpath dump end");
  }

  /**
   * check whether a classpath entry contains the given identifying string, stops on first match
   *
   * @param artefact the identifying string
   * @return the absolute path of the entry found - null if not found
   */
  private static String isOnClasspath(String artefact, boolean isJar) {
    artefact = FileManager.slashify(artefact, false);
    String cpe = null;
    if (classPathList.isEmpty()) {
      storeClassPath();
    }
    for (String entry : classPathList) {
      String sEntry = FileManager.slashify(new File(entry).getPath(), false);
      if (sEntry.contains(artefact)) {
        if (isJar) {
          if (!sEntry.endsWith(".jar")) {
            continue;
          }
          if (!new File(sEntry).getName().contains(artefact)) {
            continue;
          }
          if (new File(sEntry).getName().contains("4" + artefact)) {
            continue;
          }
        }
        cpe = new File(entry).getPath();
        break;
      }
    }
    return cpe;
  }

  public static String isJarOnClasspath(String artefact) {
    return isOnClasspath(artefact, true);
  }

  public static String isOnClasspath(String artefact) {
    return isOnClasspath(artefact, false);
  }

  public static URL fromClasspath(String artefact) {
    artefact = FileManager.slashify(artefact, false).toUpperCase();
    URL cpe = null;
    String scpe = null;
    if (classPathActual.isEmpty()) {
      storeClassPath();
    }
    for (String entry : classPathList) {
      String sEntry = FileManager.slashify(new File(entry).getPath(), false);
      if (sEntry.toUpperCase().contains(artefact)) {
        scpe = entry;
        break;
      }
    }
    if (null != scpe) {
      try {
        cpe = new URL(scpe);
      } catch (MalformedURLException e) {
      }
    }
    return cpe;
  }

  /**
   * check wether a the given URL is on classpath
   *
   * @param path URL to look for
   * @return true if found else otherwise
   */
  public static boolean isOnClasspath(URL path) {
    if (classPathActual.isEmpty()) {
      storeClassPath();
    }
    for (String entry : classPathList) {
    }
    return false;
  }
  //</editor-fold>

  //<editor-fold desc="10 folder handling">
  public static List<String> getFileList(String resFolder) {
    return getFileList(resFolder, null);
  }

  public static List<String> getFileList(String resFolder, Class classReference) {
    List<String> fileList = new ArrayList<>();
    URL dirURL;
    if (classReference == null) {
      dirURL = makeURLFromPath(resFolder);
    } else {
      if (resFolder.equals(".")) {
        resFolder = "/" + classReference.getPackage().getName().replace(".", "/");
      }
      dirURL = classReference.getResource(resFolder);
    }
    if (dirURL != null) {
      if (dirURL.getProtocol().equals("file")) {
        Map<String, List<String>> folderList = new HashMap<>();
        fileList = createFinalFolderList(getFolderFileList(dirURL, "", folderList));
      } else if (dirURL.getProtocol().equals("jar")) {
        String jarPath = dirURL.getPath().substring(5, dirURL.getPath().indexOf("!"));
        String jarFolder = dirURL.getPath().substring(dirURL.getPath().indexOf("!") + 2);
        JarFile jarFile;
        try {
          jarFile = new JarFile(URLDecoder.decode(jarPath, "UTF-8"));
        } catch (IOException e) {
          jarFile = null;
        }
        if (jarFile != null) {
          Enumeration<JarEntry> entries = jarFile.entries();
          if (entries.hasMoreElements()) {
            Map<String, List<String>> jarList = new HashMap<>();
            while (entries.hasMoreElements()) {
              String name = entries.nextElement().getName();
              if (name.startsWith(jarFolder)) {
                name = name.substring(jarFolder.length() + 1);
                if (name.endsWith("/")) {
                  jarList.put(name, new ArrayList<>());
                } else if (!name.isEmpty()) {
                  String dName = name.substring(0, name.lastIndexOf("/") + 1);
                  String fName = name.substring(dName.length());
                  if (dName.isEmpty()) {
                    jarList.put("/" + name, new ArrayList<>());
                  } else {
                    jarList.get(dName).add(fName);
                  }
                }
              }
            }
            fileList = createFinalFolderList(jarList);
          }
        }
      }
    }
    return fileList;
  }

  private static Map<String, List<String>> getFolderFileList(URL dirURL, String folder, Map<String, List<String>> folderList) {
    try {
      //TODO getFolderFileList does not work with url-names containing illegal chars (space, ...)
      File fileFolder = new File(new File(dirURL.toURI()), folder);
      String[] list = fileFolder.list();
      for (String entry : list) {
        if (new File(fileFolder, entry).isFile()) {
          if (folder.isEmpty()) {
            folderList.put("/" + entry, new ArrayList<>());
          } else {
            folderList.get(folder).add(entry);
          }
          entry = null;
        } else {
          folderList.put(folder + entry + "/", new ArrayList<>());
          getFolderFileList(dirURL, folder + entry + "/", folderList);
        }
        entry = null;
      }
    } catch (Exception ex) {
      Debug.error("");
    }
    return folderList;
  }

  private static List<String> createFinalFolderList(Map<String, List<String>> folderList) {
    List<String> fileList = new ArrayList<>();
    for (String dName : folderList.keySet()) {
      if (dName.startsWith("/")) {
        fileList.add(dName);
      } else {
        fileList.add(dName);
        fileList.addAll(folderList.get(dName));
      }
    }
    return fileList;
  }

  public static URL makeURL() {
    return makeURL("", null);
  }

  public static URL makeURL(Object main) {
    return makeURL(main, null);
  }

  public static URL makeURL(Object main, String sub) {
    String enter = enter("makeURL", "main: %s, sub: %s", main, sub);
    if (main == null) {
      error("makeURL: 1st parameter main is null");
      return null;
    }
    URL url = null;
    File mainFile = null;
    String mainPath = "";
    boolean isJar = false;
    boolean isHTTP = false;
    if (main instanceof File) {
      mainFile = (File) main;
    } else if (main instanceof String) {
      mainPath = (String) main;
      mainFile = new File(mainPath);
    } else if (main instanceof URL) {
      URL mainURL = (URL) main;
      if (sub != null) {
        if (mainURL.getProtocol().equals("jar")) {
          mainPath = mainURL.getPath();
          sub = sub.replace("\\", "/");
          if (sub.endsWith("/")) {
            sub = sub.substring(0, sub.length() - 1);
          }
          if (sub.startsWith("/")) {
            String[] parts = mainPath.split(".jar!");
            mainPath = parts[0] + ".jar!" + sub;
          } else {
            if (mainPath.endsWith("/")) {
              mainPath = mainPath + sub;
            } else {
              mainPath = mainPath + "/" + sub;
            }
          }
          try {
            mainURL = new URL("jar:" + mainPath);
          } catch (IOException e) {
            e.printStackTrace();
          }
          return mainURL;
        } else {
          error(enter);
          error("makeURL: URL protocol not implemented");
        }
      }
      return mainURL;
    }
    if (!mainFile.isAbsolute()) {
      if (mainPath.startsWith("http:") || mainPath.startsWith("https:")) {
        isHTTP = true;
      } else {
        mainFile = new File(getWorkDir(), mainFile.getPath());
        debug("makeURL: mainFile relative: in current workdir: %s", getWorkDir());
      }
    }
    if (isHTTP) {
      if (sub != null) {
        if (!mainPath.endsWith("/")) {
          mainPath += "/";
        }
        if (sub.startsWith("/")) {
          sub = sub.substring(1);
        }
        mainPath += sub;
      }
      try {
        url = new URL(mainPath);
      } catch (MalformedURLException e) {
        error(enter);
        error("makeURL: net url malformed: %s (%s)", mainPath, e.getMessage());
      }
    }
    if (!isHTTP) {
      if (mainFile.getPath().endsWith(".jar") || mainFile.getPath().contains(".jar!")) {
        isJar = true;
      }
      if (!isJar && sub != null) {
        mainFile = new File(mainFile, sub);
      }
      try {
        if (mainFile.getPath().contains("%")) {
          try {
            mainFile = new File(URLDecoder.decode(mainFile.getPath(), "UTF-8"));
          } catch (Exception e) {
            error("makeURL: mainFile with %%: not decodable(UTF-8): %s (%s)", mainFile, e.getMessage());
          }
        }
        mainFile = mainFile.getCanonicalFile();
        if (isJar) {
          String[] parts = mainFile.getPath().split("\\.jar");
          String jarPart = parts[0] + ".jar";
          String subPart = sub != null ? sub : "";
          if (parts.length > 1 && parts[1].length() > 1) {
            subPart = (parts[1].startsWith("!") ? parts[1].substring(2) : parts[1].substring(1));
            if (sub != null) subPart += "/" + sub;
          }
          subPart = "!/" + subPart.replace("\\", "/");
          subPart = subPart.replace("//", "/");
          url = new URL("jar:file:" + jarPart + subPart);
          mainFile = new File(jarPart);
        } else {
          url = mainFile.toURI().toURL();
        }
      } catch (MalformedURLException e) {
        error(enter);
        error("makeURL: url malformed: %s (%s)", mainFile, e.getMessage());
      } catch (IOException e) {
        error(enter);
        error("makeURL: mainFile.getCanonicalFile().toURI().toURL(): %s (%s)", mainFile, e.getMessage());
      }
      if (!mainFile.exists()) {
        error(enter);
        error("makeURL: file does not exist: %s", mainFile);
        return null;
      }
    }
    exit("makeURL", "url: %s", url);
    return url;
  }

  private static URL makeURLFromPath(String path) {
    URL dirURL;
    if (path.startsWith("<appdata>")) {
      String path1 = getAppDataPath().getAbsolutePath();
      path = path.replace("<appdata>", path1);
    }
    try {
      File resFolderFile = new File(path);
      if (!resFolderFile.isAbsolute()) {
        resFolderFile = new File(resFolderFile.getAbsolutePath());
      }
      dirURL = new URL("file:" + (runningWindows() ? "/" : "") + resFolderFile);
    } catch (MalformedURLException e) {
      dirURL = null;
    }
    return dirURL;
  }

  public static File urlToFile(URL url) {
    File file = null;
    String path = url.getPath();
    if (url.getProtocol().equals("jar") || url.getProtocol().equals("file")) {
      path = path.replace("jar:", "");
      path = path.replace("file:", "");
      if (url.getProtocol().equals("jar")) {
        path = path.split("!/")[0];
      }
      file = new File(path);
      if (path.contains("%")) {
        try {
          file = new File(URLDecoder.decode(path, "UTF-8"));
        } catch (Exception e) {
          error("urlToFile: not decodable(UTF-8): %s (%s)", url, e.getMessage());
        }
      }
    }
    return file;
  }

  public static File asFolder(String option) {
    if (null == option) {
      return null;
    }
    File folder = new File(option);
    if (!folder.isAbsolute()) {
      folder = new File(Commons.getWorkDir(), option);
    }
    if (folder.isDirectory() && folder.exists()) {
      return folder;
    }
    return null;
  }
  //</editor-fold>

  //<editor-fold desc="15 file handling">
  public static List<String> getContentList(String res) {
    return getContentList(res, Commons.class);
  }

  public static List<String> getContentList(String resFolder, Class classReference) {
    debug("getContentList(res: %s, ref: %s)", resFolder, classReference);
    List<String> resList = new ArrayList<>();
    if (!parmsValid(resFolder, classReference)) {
      return resList;
    }
    String resFile = new File(resFolder, "sikulixcontent.txt").getPath();
    if (runningWindows()) {
      resFile = resFile.replace("\\", "/");
    }
    String content = copyResourceToString(resFile, classReference);
    debug("getResourceList: %s\n(%s)", resFile, content);
    if (!content.isEmpty()) {
      String[] names = content.split("\n");
      for (String name : names) {
        if (name.equals("sikulixcontent")) continue;
        resList.add(name.trim());
      }
    }
    return resList;
  }

  public static String copyResourceToString(String res, Class classReference) {
    InputStream stream = classReference.getResourceAsStream(res);
    String content = "";
    try {
      if (stream != null) {
        content = new String(copy(stream));
        stream.close();
      } else {
        Commons.trace("not found: %s", res);
      }
    } catch (Exception ex) {
      Commons.trace("not found: %s", res);
    }
    return content;
  }

  public static boolean copyResourceToFile(String res, Class classReference, File file) {
    InputStream stream = classReference.getResourceAsStream(res);
    OutputStream out;
    try {
      out = new FileOutputStream(file);
    } catch (FileNotFoundException e) {
      return false;
    }
    try {
      if (stream != null) {
        copy(stream, out);
        stream.close();
      }
    } catch (Exception ex) {
      return false;
    }
    return true;
  }

  private static void copy(InputStream in, OutputStream out) throws IOException {
    byte[] tmp = new byte[8192];
    int len;
    while (true) {
      len = in.read(tmp);
      if (len <= 0) {
        break;
      }
      out.write(tmp, 0, len);
    }
    out.flush();
  }

  //TODO revert to private after not needed in RunTime
  public static byte[] copy(InputStream inputStream) {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    byte[] buffer = new byte[1024];
    int length = 0;
    try {
      while ((length = inputStream.read(buffer)) != -1) {
        baos.write(buffer, 0, length);
      }
      inputStream.close();
    } catch (IOException e) {
    }
    return baos.toByteArray();
  }

  public static File asFile(String option) {
    if (null == option) {
      return null;
    }
    if (null == asFolder(option)) {
      File file = new File(option);
      if (!file.isAbsolute()) {
        file = new File(Commons.getWorkDir(), option);
      }
      if (file.exists()) {
        return file;
      }
    }
    return null;
  }

  /**
   * Copy a file *src* to the folder *dest*. If a file with the
   * same name exists in that path, add a unique suffix -N.
   *
   * @param fSrc  source file
   * @param folder destination folder
   * @return the destination file if ok, null otherwise
   */
  public static File smartCopy(File fSrc, File folder) {
    String newName = fSrc.getName();
    File fDest = new File(folder, newName);
    if (fSrc.equals(fDest)) {
      return fDest;
    }
    fDest = getUniqueFilename(fDest);
    try {
      FileUtils.copyFile(fSrc, fDest);
      return fDest;
    } catch (IOException e) {
    }
    return null;
  }

  /**
   * check if file exists and in case create a unique filename by adding a suffix -N,
   * where N starts with 1 and is incremented until unique
   * @param file source file
   * @return file made unique
   */
  public static File getUniqueFilename(File file) {
    if (!file.exists()) {
      return file;
    }
    final String ext = FilenameUtils.getExtension(file.getName());
    final String name = FilenameUtils.getBaseName(file.getName());
    File folder = file.getParentFile();
    final Matcher matcher = Pattern.compile("^(.*)\\-([0-9]+)$").matcher(name);
    String newName = name;
    File newFile;
    if (matcher.find()) {
      newName = matcher.group(1);
      int ix = Integer.parseInt(matcher.group(2)) + 1;
      newFile = new File(folder, newName + "-" + ix +"." + ext);
      while (newFile.exists()) {
        newFile = new File(folder, newName + "-" + ++ix +"." + ext);
      }
    } else {
      newFile = new File(folder, newName + "-1." + ext);
    }
    return newFile;
  }
  //</editor-fold>

  //<editor-fold desc="20 library handling">
  private static final String libOpenCVclassref = "nu.pattern.OpenCV";

  public static void loadOpenCV() {
    if (libOpenCVloaded) {
      return;
    }
    String libName = Core.NATIVE_LIBRARY_NAME;

    // On Linux, we bypass nu.pattern.OpenCV.loadLocally() because Apertix
    // 4.10.0-3+ ships two native variants (modern + manylinux_2_28-legacy)
    // and the consumer is expected to pick the right one based on the
    // runtime glibc version. loadLocally() is only aware of the modern path.
    if (runningLinux()) {
      if (loadOpenCVLinuxTiered(libName)) {
        libOpenCVloaded = true;
        return;
      }
    } else {
      // macOS / Windows: single-tier. The native is kept in the cache from one
      // start to the next, so only the first start pays for its extraction.
      String cachedName = runningWindows() ? libName + ".dll" : "lib" + libName + ".dylib";
      if (loadCachedNative(getNativeLibDir() + "/" + cachedName, cachedName)) {
        libOpenCVloaded = true;
        startLog(1, "[OculiX] OpenCV loaded from the native cache");
        return;
      }
      // The cache could not be used: hand off to Apertix's loader, which
      // extracts a fresh copy into the temp folder on every start.
      try {
        Class<?> opencvClass = Class.forName(libOpenCVclassref);
        String[] tryMethods = { "loadLocally", "loadShared" };
        for (String m : tryMethods) {
          try {
            opencvClass.getMethod(m).invoke(null);
            libOpenCVloaded = true;
            startLog(1, "[OculiX] OpenCV loaded via " + libOpenCVclassref + "." + m + "()");
            return;
          } catch (NoSuchMethodException nsme) {
            startLog(3, "[OculiX] " + libOpenCVclassref + "." + m + "() not found, trying next");
          } catch (Throwable e) {
            startLog(3, "[OculiX] " + libOpenCVclassref + "." + m + "() threw: "
                + e.getClass().getSimpleName() + ": " + e.getMessage());
          }
        }
      } catch (ClassNotFoundException cnfe) {
        startLog(3, "[OculiX] " + libOpenCVclassref + " not on classpath (Apertix jar missing?)");
      } catch (Throwable e) {
        startLog(3, "[OculiX] Apertix stage failed: "
            + e.getClass().getSimpleName() + ": " + e.getMessage());
      }
    }

    // 2. System.loadLibrary (lib already on java.library.path)
    try {
      System.loadLibrary(libName);
      libOpenCVloaded = true;
      startLog(1, "[OculiX] OpenCV loaded via System.loadLibrary(" + libName + ")");
      return;
    } catch (Throwable e) {
      startLog(3, "[OculiX] System.loadLibrary(" + libName + ") failed: " + e.getMessage());
    }

    // 3. Manual extraction fallback for macOS / Windows (Linux already
    //    exhausted its tiered attempts in step 1).
    String resource = null;
    String fileName = null;
    String nativeDir = getNativeLibDir();
    if (runningWindows()) {
      resource = nativeDir + "/" + libName + ".dll";
      fileName = libName + ".dll";
    } else if (runningMac()) {
      resource = nativeDir + "/lib" + libName + ".dylib";
      fileName = "lib" + libName + ".dylib";
    }
    if (resource != null && extractAndLoad(resource, fileName)) {
      libOpenCVloaded = true;
      return;
    }

    startLog(3, "[OculiX] FATAL: OpenCV native library '" + libName + "' could NOT be loaded. "
        + "Next new Mat() call will throw UnsatisfiedLinkError.");
  }

  // GLIBC version below which we must use the legacy tier.
  private static final int OPENCV_MODERN_GLIBC_MAJOR = 2;
  private static final int OPENCV_MODERN_GLIBC_MINOR = 38;
  // GLIBC version baked into the legacy tier (manylinux_2_28).
  private static final int OPENCV_LEGACY_GLIBC_MINOR = 28;

  /**
   * Linux-only: pick the right Apertix native tier (modern vs legacy) based
   * on the runtime glibc version, extract and load. Returns true on success.
   */
  private static boolean loadOpenCVLinuxTiered(String libName) {
    String fileName = "lib" + libName + ".so";
    String archDir = runningArm64() ? "linux-aarch64" : "linux-x86-64";
    int[] glibc = detectGlibcVersion();

    boolean useLegacy;
    String reason;
    if (glibc == null) {
      useLegacy = true;
      reason = "glibc detection failed (musl?), defaulting to legacy tier";
    } else if (glibc[0] < OPENCV_MODERN_GLIBC_MAJOR
        || (glibc[0] == OPENCV_MODERN_GLIBC_MAJOR && glibc[1] < OPENCV_LEGACY_GLIBC_MINOR)) {
      useLegacy = true;
      reason = "glibc " + glibc[0] + "." + glibc[1] + " is below legacy minimum "
          + OPENCV_MODERN_GLIBC_MAJOR + "." + OPENCV_LEGACY_GLIBC_MINOR
          + " — load may still fail";
    } else if (glibc[0] == OPENCV_MODERN_GLIBC_MAJOR && glibc[1] < OPENCV_MODERN_GLIBC_MINOR) {
      useLegacy = true;
      reason = "glibc " + glibc[0] + "." + glibc[1] + " < "
          + OPENCV_MODERN_GLIBC_MAJOR + "." + OPENCV_MODERN_GLIBC_MINOR + ", using legacy tier";
    } else {
      useLegacy = false;
      reason = "glibc " + glibc[0] + "." + glibc[1] + " >= "
          + OPENCV_MODERN_GLIBC_MAJOR + "." + OPENCV_MODERN_GLIBC_MINOR + ", using modern tier";
    }
    startLog(3, "[OculiX] " + reason);

    String firstTier = useLegacy ? archDir + "-legacy" : archDir;
    if (extractAndLoad(firstTier + "/" + fileName, fileName)) {
      startLog(1, "[OculiX] OpenCV loaded from " + firstTier + "/");
      return true;
    }

    // Cascade: if modern was the first choice and failed, retry with legacy
    // before giving up. Covers e.g. systems where glibc reports >= 2.38 but
    // libstdc++ is too old, or where detection misread the runtime.
    if (!useLegacy) {
      String fallbackTier = archDir + "-legacy";
      startLog(3, "[OculiX] modern tier load failed, retrying with " + fallbackTier + "/");
      if (extractAndLoad(fallbackTier + "/" + fileName, fileName)) {
        startLog(3, "[OculiX] OpenCV loaded from " + fallbackTier + "/ (cascade fallback)");
        return true;
      }
    }
    return false;
  }

  /** JNA binding to libc's gnu_get_libc_version(), present on glibc systems. */
  private interface LibC extends com.sun.jna.Library {
    String gnu_get_libc_version();
  }

  /**
   * Returns {major, minor} of the runtime glibc, or null if not detectable
   * (e.g. musl-based systems like Alpine, or non-Linux platforms).
   */
  private static int[] detectGlibcVersion() {
    if (!runningLinux()) return null;
    // 1. JNA → gnu_get_libc_version (cleanest, no process spawn).
    try {
      LibC libc = com.sun.jna.Native.load("c", LibC.class);
      return parseGlibcVersion(libc.gnu_get_libc_version());
    } catch (Throwable ignored) {
      // Symbol absent (musl) or JNA failure — try ldd.
    }
    // 2. Fallback: parse `ldd --version` first line.
    try {
      Process p = new ProcessBuilder("ldd", "--version").redirectErrorStream(true).start();
      try (java.io.BufferedReader br = new java.io.BufferedReader(
          new java.io.InputStreamReader(p.getInputStream()))) {
        String firstLine = br.readLine();
        p.waitFor();
        if (firstLine != null) {
          Matcher m = Pattern.compile("(\\d+)\\.(\\d+)").matcher(firstLine);
          if (m.find()) {
            return new int[] { Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)) };
          }
        }
      }
    } catch (Throwable ignored) {
    }
    return null;
  }

  private static int[] parseGlibcVersion(String v) {
    if (v == null) return null;
    String[] parts = v.split("\\.");
    if (parts.length < 2) return null;
    try {
      return new int[] { Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()) };
    } catch (NumberFormatException nfe) {
      return null;
    }
  }

  private static final String libLegerixClassref = "io.github.julienmerconsulting.legerix.Legerix";
  private static volatile boolean libTesseractAttempted = false;
  private static volatile boolean libTesseractLoaded = false;
  private static volatile String libTesseractDataPath = null;
  // Absolute paths of the Legerix-extracted shared libraries. Octachorix
  // binds by absolute path only (no short-name resolution), so these two are
  // the whole contract between the native provisioner and the OCR binding.
  private static volatile String libTesseractLibraryPath = null;
  private static volatile String libLeptonicaLibraryPath = null;
  private static volatile String libTesseractFailure = null;

  public static boolean isTesseractLoaded() {
    loadTesseract();
    return libTesseractLoaded;
  }

  public static String getTesseractDataPath() {
    loadTesseract();
    return libTesseractDataPath;
  }

  /** Absolute path of the bundled libtesseract, or null if Legerix did not deliver. */
  public static String getTesseractLibraryPath() {
    loadTesseract();
    return libTesseractLibraryPath;
  }

  /** Absolute path of the bundled libleptonica, or null if Legerix did not deliver. */
  public static String getLeptonicaLibraryPath() {
    loadTesseract();
    return libLeptonicaLibraryPath;
  }

  /** Why the bundled Tesseract is unavailable, or null when it is. */
  public static String getTesseractFailure() {
    loadTesseract();
    return libTesseractFailure;
  }

  /**
   * Provisions the bundled Tesseract through Legerix on first use. Concurrent callers wait for
   * that first provisioning to finish; later calls return at once, whatever its outcome.
   */
  public static void loadTesseract() {
    if (libTesseractAttempted) {
      return;
    }
    synchronized (Commons.class) {
      if (libTesseractAttempted) {
        return;
      }
      try {
        provisionTesseract();
      } finally {
        libTesseractAttempted = true;
      }
    }
  }

  private static void provisionTesseract() {
    File nativesDir = null;
    String version = "?";
    try {
      Class<?> legerix = Class.forName(libLegerixClassref);
      try {
        // Legerix extracts the platform natives + tessdata to its cache and
        // returns the natives directory. It also dlopen()s the pair itself,
        // which is harmless: Octachorix re-binds the very same files by
        // absolute path, so the loader hands back the already-mapped image.
        Object dir = legerix.getMethod("loadNatives").invoke(null);
        if (dir != null) {
          nativesDir = new File(dir.toString());
        }
      } catch (Throwable e) {
        Throwable cause = e.getCause() != null ? e.getCause() : e;
        libTesseractFailure = "Legerix.loadNatives() failed: "
            + cause.getClass().getSimpleName() + ": " + cause.getMessage();
        startLog(3, "[OculiX] " + libTesseractFailure);
      }
      try {
        Object v = legerix.getMethod("getTesseractVersion").invoke(null);
        if (v != null) version = v.toString();
      } catch (Throwable ignore) { }
      // Recover the tessdata path even if loadNatives() failed — Legerix may
      // have populated extractionDir during its setup phase.
      try {
        Object tessdataPath = legerix.getMethod("getTessdataPath").invoke(null);
        if (tessdataPath != null) {
          File p = new File(tessdataPath.toString());
          if (p.isDirectory() && hasAnyTraineddata(p)) {
            libTesseractDataPath = p.getAbsolutePath();
          }
        }
      } catch (Throwable ignore) { }
      // Last resort for the language data: extract /tessdata/*.traineddata
      // directly from our own classpath into a stable cache folder.
      if (libTesseractDataPath == null) {
        File extracted = extractBundledTessdata();
        if (extracted != null) {
          libTesseractDataPath = extracted.getAbsolutePath();
        }
      }
    } catch (ClassNotFoundException cnfe) {
      libTesseractFailure = libLegerixClassref + " not on classpath (Legerix jar missing?)";
      startLog(3, "[OculiX] " + libTesseractFailure + " — OCR unavailable.");
      return;
    }
    if (nativesDir != null) {
      File tesseract = findNativeLibrary(nativesDir, "tesseract");
      File leptonica = findNativeLibrary(nativesDir, "lept");
      if (tesseract == null || leptonica == null) {
        libTesseractFailure = "Legerix natives dir has no tesseract/leptonica library: " + nativesDir;
        startLog(3, "[OculiX] " + libTesseractFailure);
      } else {
        libTesseractLibraryPath = tesseract.getAbsolutePath();
        libLeptonicaLibraryPath = leptonica.getAbsolutePath();
        libTesseractLoaded = true;
        libTesseractFailure = null;
        startLog(3, "[OculiX] Tesseract " + version + " via Legerix, bound by Octachorix: "
            + libTesseractLibraryPath + " (tessdata=" + libTesseractDataPath + ")");
      }
    }
    if (!libTesseractLoaded) {
      startLog(3, "[OculiX] No bundled Tesseract available — OCR calls will fail: " + libTesseractFailure);
    }
  }

  /**
   * Picks the shared library whose base name starts with {@code stem} (with or
   * without a {@code lib} prefix) in the Legerix natives directory: on Windows
   * {@code tesseract55.dll} / {@code leptonica-1.87.0.dll}, on Linux
   * {@code libtesseract.so.5} / {@code libleptonica.so.6}, on macOS
   * {@code libtesseract.5.dylib} / {@code libleptonica.6.dylib}. A versioned
   * name (one carrying a digit) beats an unversioned alias such as
   * {@code libtesseract.dylib}; among equals the shortest name wins. Empty
   * files are ignored.
   */
  private static File findNativeLibrary(File dir, String stem) {
    File[] files = dir.listFiles();
    if (files == null) return null;
    File best = null;
    int bestRank = Integer.MAX_VALUE;
    for (File f : files) {
      if (!f.isFile() || f.length() == 0) continue;
      String n = f.getName().toLowerCase(java.util.Locale.ROOT);
      boolean isLib = n.endsWith(".dll") || n.contains(".so") || n.endsWith(".dylib");
      if (!isLib) continue;
      String base = n.startsWith("lib") ? n.substring(3) : n;
      if (!base.startsWith(stem)) continue;
      boolean versioned = n.chars().anyMatch(Character::isDigit);
      int rank = (versioned ? 0 : 1_000) + n.length();
      if (rank < bestRank) {
        bestRank = rank;
        best = f;
      }
    }
    return best;
  }

  private static boolean hasAnyTraineddata(File dir) {
    String[] names = dir.list();
    if (names == null) return false;
    for (String n : names) {
      if (n.endsWith(".traineddata")) return true;
    }
    return false;
  }

  private static File extractBundledTessdata() {
    // Bundled languages in Legerix 5.5.x: eng, fra, spa, chi_sim, hin, plus osd
    String[] langs = {"eng", "fra", "spa", "chi_sim", "hin", "osd"};
    File target = new File(getAppDataPath(), "OculixTesseract/tessdata");
    if (!target.exists() && !target.mkdirs()) {
      return null;
    }
    int extracted = 0;
    for (String lang : langs) {
      File out = new File(target, lang + ".traineddata");
      if (out.exists() && out.length() > 0) {
        extracted++;
        continue;
      }
      String resource = "/tessdata/" + lang + ".traineddata";
      try (java.io.InputStream is = Commons.class.getResourceAsStream(resource)) {
        if (is == null) continue;
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
          byte[] buf = new byte[8192];
          int n;
          while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
        }
        extracted++;
      } catch (Throwable e) {
        startLog(3, "[OculiX] Failed to extract " + resource + ": " + e.getMessage());
      }
    }
    return extracted > 0 ? target : null;
  }

  private static void cleanStaleTempDirs() {
    File tmpDir = getTempFolder();
    if (tmpDir == null) {
        tmpDir = new File(System.getProperty("java.io.tmpdir"));
    }
    File[] staleDirs = tmpDir.listFiles(file ->
        file.isDirectory() && file.getName().startsWith("oculix-opencv-"));
    if (staleDirs == null) return;
    long dayElapsedMillis = 24L * 60 * 60 * 1000;
    long cutoff = System.currentTimeMillis() - dayElapsedMillis;
    for (File dir : staleDirs) {
      if (dir.lastModified() < cutoff) {
        try {
          Debug.log("Removing stale OpenCV temp directory: %s", dir.toString());
          FileUtils.deleteDirectory(dir);
        } catch (IOException e) {
          Debug.error("cleanStaleTempDirs: failed to delete %s: %s", dir, e.getMessage());
        }
      }
    }
  }

  /**
   * Loads a native shipped as a classpath resource: from the native cache when
   * it can be used, else from a fresh copy extracted to the temp folder.
   * Returns true on success. Caller is responsible for setting libOpenCVloaded
   * when the loaded resource is the OpenCV native.
   */
  private static boolean extractAndLoad(String resourcePath, String fileName) {
    File cached = cachedNative(resourcePath, fileName);
    if (cached != null) {
      // Same bytes as the resource: a copy in the temp folder would load, or
      // fail to load, the very same way.
      return loadNativeFile(cached);
    }
    try {
      java.io.InputStream is = Commons.class.getClassLoader().getResourceAsStream(resourcePath);
      if (is == null) {
        // Some classloaders want a leading slash when going through Class, not ClassLoader.
        is = Commons.class.getResourceAsStream("/" + resourcePath);
      }
      if (is == null) {
        startLog(3, "[OculiX] jar resource not found on classpath: " + resourcePath);
        return false;
      }
      String pid = String.valueOf(ProcessHandle.current().pid());
      Path tempDir = Files.createTempDirectory("oculix-opencv-" + pid + "-");
      File tempLib = tempDir.resolve(fileName).toFile();
      tempDir.toFile().deleteOnExit();  // 2nd: delete folder
      tempLib.deleteOnExit();           // 1st: delete file
      Debug.log("Creating OpenCV temp lib: %s", tempLib.toString());
      try (java.io.FileOutputStream fos = new java.io.FileOutputStream(tempLib)) {
        byte[] buf = new byte[8192];
        int len;
        while ((len = is.read(buf)) > 0) {
          fos.write(buf, 0, len);
        }
      } finally {
        is.close();
      }
      System.load(tempLib.getAbsolutePath());
      startLog(3, "[OculiX] native loaded from jar resource: " + tempLib);
      return true;
    } catch (Throwable e) {
      startLog(3, "[OculiX] jar extraction of " + resourcePath + " failed: "
          + e.getClass().getSimpleName() + ": " + e.getMessage());
      return false;
    }
  }

  /**
   * Loads a native from the native cache, extracting it first when the cache
   * has no copy of it or a copy that differs from the resource.
   *
   * @param resourcePath classpath path of the native, e.g. {@code win32-x86-64/opencv_java4140.dll}
   * @param fileName     name of the native in the cache
   * @return true when the native is loaded
   */
  private static boolean loadCachedNative(String resourcePath, String fileName) {
    File cached = cachedNative(resourcePath, fileName);
    return cached != null && loadNativeFile(cached);
  }

  private static boolean loadNativeFile(File file) {
    try {
      System.load(file.getAbsolutePath());
      startLog(1, "[OculiX] native loaded: " + file);
      return true;
    } catch (Throwable e) {
      startLog(3, "[OculiX] loading " + file + " failed: "
          + e.getClass().getSimpleName() + ": " + e.getMessage());
      return false;
    }
  }

  /**
   * The folder the natives are kept in from one start to the next:
   * {@code %LOCALAPPDATA%\apertix} on Windows, {@code ~/.cache/apertix}
   * elsewhere. Same layout as the one Legerix uses for its own natives.
   */
  private static Path nativeCacheRoot() {
    if (runningWindows()) {
      String localAppData = System.getenv("LOCALAPPDATA");
      if (localAppData != null && !localAppData.isEmpty()) {
        return java.nio.file.Paths.get(localAppData, "apertix");
      }
    }
    return java.nio.file.Paths.get(System.getProperty("user.home"), ".cache", "apertix");
  }

  /**
   * The cached file of a native shipped as a classpath resource, in
   * {@code <cache>/<Apertix version>/<tier>/}. Null when the resource is not
   * on the classpath or the cache cannot be written: the caller then falls
   * back to an extraction into the temp folder.
   */
  private static File cachedNative(String resourcePath, String fileName) {
    URL resource = Commons.class.getClassLoader().getResource(resourcePath);
    if (resource == null) {
      // Some classloaders want a leading slash when going through Class, not ClassLoader.
      resource = Commons.class.getResource("/" + resourcePath);
    }
    if (resource == null) {
      return null;
    }
    int slash = resourcePath.lastIndexOf('/');
    String tier = slash > 0 ? resourcePath.substring(0, slash) : "native";
    String version = sxversionapertix == null || sxversionapertix.isEmpty() ? "unknown" : sxversionapertix;
    try {
      return cachedNative(resource, nativeCacheRoot().resolve(version).resolve(tier), fileName).toFile();
    } catch (Throwable e) {
      startLog(1, "[OculiX] native cache not usable for " + resourcePath + ": "
          + e.getClass().getSimpleName() + ": " + e.getMessage());
      return null;
    }
  }

  /**
   * Makes sure a folder holds an exact copy of a resource, and writes that
   * copy only when it is missing or differs.
   *
   * <p>The copy is compared to the resource by size and CRC-32. For a resource
   * inside a jar both come from the jar's directory, so the resource itself is
   * not read. A new copy is written next to its target and moved into place
   * atomically: another JVM starting at the same time never sees half a file.
   *
   * @param resource the resource to copy
   * @param dir      folder of the copy, created when missing
   * @param fileName name of the copy
   * @return the copy
   * @throws IOException when the resource cannot be read or the copy cannot be
   *                     written, e.g. because another JVM has a different
   *                     copy of the same name loaded
   */
  static Path cachedNative(URL resource, Path dir, String fileName) throws IOException {
    long[] expected = resourceSizeAndCrc(resource);
    Path target = dir.resolve(fileName);
    if (Files.isRegularFile(target) && Files.size(target) == expected[0]) {
      long[] found;
      try (InputStream in = Files.newInputStream(target)) {
        found = sizeAndCrc(in);
      }
      if (found[1] == expected[1]) {
        return target;
      }
    }
    Files.createDirectories(dir);
    Path part = Files.createTempFile(dir, fileName, ".part");
    try (InputStream in = resource.openStream()) {
      Files.copy(in, part, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      Files.move(part, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
          java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException e) {
      Files.deleteIfExists(part);
      throw e;
    }
    startLog(1, "[OculiX] native extracted to the cache: " + target);
    return target;
  }

  /** Size and CRC-32 of a resource, read from the jar's directory when it is in a jar. */
  private static long[] resourceSizeAndCrc(URL resource) throws IOException {
    URLConnection connection = resource.openConnection();
    if (connection instanceof JarURLConnection) {
      JarEntry entry = ((JarURLConnection) connection).getJarEntry();
      if (entry != null && entry.getSize() >= 0 && entry.getCrc() >= 0) {
        return new long[]{entry.getSize(), entry.getCrc()};
      }
    }
    try (InputStream in = resource.openStream()) {
      return sizeAndCrc(in);
    }
  }

  private static long[] sizeAndCrc(InputStream in) throws IOException {
    java.util.zip.CRC32 crc = new java.util.zip.CRC32();
    long size = 0;
    byte[] buffer = new byte[65536];
    int n;
    while ((n = in.read(buffer)) > 0) {
      crc.update(buffer, 0, n);
      size += n;
    }
    return new long[]{size, crc.getValue()};
  }

  private static final String jarLibsPath = "/sikulixlibs/";
  private static List<String> libsLoaded = new ArrayList<>();
  public static final String LIB_JXGRABKEY = "JXGrabKey";

  public static boolean loadLib(String libName) {
    if (!libsLoaded.contains(libName)) {
      // opencv géré par Apertix/JNA - skip chargement natif
      if (libName.startsWith("opencv_java")) {
        libsLoaded.add(libName);
        return true;
      }
      String libFileName = libName;
      if (Commons.runningWindows()) {
        libFileName += ".dll";
      } else if (Commons.runningMac()) {
        libFileName = "lib" + libName + ".dylib";
      } else if (Commons.runningLinux()) {
        libFileName = "lib" + libName + ".so";
      }
      if (libName.equals(LIB_JXGRABKEY)) {
        if (doLoadLib(Commons.class, jarLibsPath, libFileName)) {
          libsLoaded.add(libName);
          return true;
        }
      }
      terminate(999, "Commons.loadLib: %s");
    }
    return true;
  }

  private static boolean doLoadLib(Class classRef, String resPath, String fileName) {
    File fLibsFolder = Commons.getLibsFolder();
    if (fLibsFolder.exists()) {
      if (!Commons.hasVersionFile(fLibsFolder)) {
        FileManager.deleteFileOrFolder(fLibsFolder);
      }
    }
    if (!fLibsFolder.exists()) {
      fLibsFolder.mkdirs();
      if (!fLibsFolder.exists()) {
        terminate(999, "Commons.loadLib: %s: create failed", fLibsFolder);
      }
      makeVersionFile(fLibsFolder);
    }
    File libFile = new File(fLibsFolder, fileName);
    try (FileOutputStream outFile = new FileOutputStream(libFile);
         InputStream inStream = classRef.getResourceAsStream(resPath + fileName)) {
      copy(inStream, outFile);
    } catch (Exception ex) {
      terminate(999, "Commons.loadLib: %s: export failed", fileName);
    }
    try {
      System.load(libFile.getAbsolutePath());
    } catch (Exception e) {
      terminate(999, "Commons.loadLib: %s: load failed" + libFile);
    }
    return true;
  }

  private static boolean didExport = false;

  public static boolean shouldExport() {
    return didExport;
  }

  public static String jnaPathAdd(String sFolder) {
    String jnaPath = System.getProperty("jna.library.path");
    if (null == jnaPath) {
      jnaPath = "";
    }
    File folder = new File(sFolder);
    if (!folder.exists()) {
      return null;
    }
    if (!jnaPath.isEmpty()) {
      jnaPath = File.pathSeparator + jnaPath;
    }
    jnaPath = folder.getAbsolutePath() + jnaPath;
    System.setProperty("jna.library.path", jnaPath);
    return jnaPath;
  }
  //</editor-fold>

  //<editor-fold defaultstate="collapsed" desc="15 handling resources from classpath">

  private static int lvl = 3;
  private static boolean testing = false;
  private static Class clsRef = Commons.class;


  /**
   * export all resource files from the given subtree on classpath to the given folder retaining the subtree<br>
   * to export a specific file from classpath use extractResourceToFile or extractResourceToString
   *
   * @param fpRessources path of the subtree relative to root
   * @param fFolder      folder where to export (if null, only list - no export)
   * @param filter       implementation of interface FilenameFilter or null for no filtering
   * @return the filtered list of files (compact sikulixcontent format)
   */
  public static List<String> extractResourcesToFolder(String fpRessources, File fFolder, FilenameFilter filter) {
    List<String> content;
    content = resourceList(fpRessources, filter);
    if (content == null) {
      return null;
    }
    if (fFolder == null) {
      return content;
    }
    return doExtractToFolderWithList(fpRessources, fFolder, content);
  }

  public static List<String> doExtractToFolderWithList(String fpRessources, File fFolder, List<String> content) {
    int count = 0;
    int ecount = 0;
    String subFolder = "";
    if (content != null && content.size() > 0) {
      for (String eFile : content) {
        if (eFile == null) {
          continue;
        }
        if (eFile.endsWith("/")) {
          subFolder = eFile.substring(0, eFile.length() - 1);
          continue;
        }
        if (!subFolder.isEmpty()) {
          eFile = new File(subFolder, eFile).getPath();
        }
        if (extractResourceToFile(fpRessources, eFile, fFolder)) {
          log(lvl + 1, "extractResourceToFile done: %s", eFile);
          count++;
        } else {
          ecount++;
        }
      }
    }
    if (ecount > 0) {
      log(lvl, "files exported: %d - skipped: %d from %s to:\n %s", count, ecount, fpRessources, fFolder);
    } else {
      log(lvl, "files exported: %d from: %s to:\n %s", count, fpRessources, fFolder);
    }
    return content;
  }

  /**
   * export all resource files from the given subtree in given jar to the given folder retaining the subtree
   *
   * @param aJar         absolute path to an existing jar or a string identifying the jar on classpath (no leading /)
   * @param fpRessources path of the subtree or file relative to root
   * @param fFolder      folder where to export (if null, only list - no export)
   * @param filter       implementation of interface FilenameFilter or null for no filtering
   * @return the filtered list of files (compact sikulixcontent format)
   */
  public static List<String> extractResourcesToFolderFromJar(String aJar, String fpRessources, File fFolder, FilenameFilter
      filter) {
    List<String> content = new ArrayList<String>();
    File faJar = new File(aJar);
    URL uaJar = null;
    fpRessources = FileManager.slashify(fpRessources, false);
    if (faJar.isAbsolute()) {
      if (!faJar.exists()) {
        log(-1, "extractResourcesToFolderFromJar: does not exist:\n%s", faJar);
        return null;
      }
      try {
        uaJar = new URL("jar", null, "file:" + aJar);
      } catch (MalformedURLException ex) {
        log(-1, "extractResourcesToFolderFromJar: bad URL for:\n%s", faJar);
        return null;
      }
    } else {
      uaJar = fromClasspath(aJar);
      if (uaJar == null) {
        log(-1, "extractResourcesToFolderFromJar: not on classpath: %s", aJar);
        return null;
      }
      try {
        String sJar = "file:" + uaJar.getPath() + "!/";
        uaJar = new URL("jar", null, sJar);
      } catch (MalformedURLException ex) {
        log(-1, "extractResourcesToFolderFromJar: bad URL for:\n%s", uaJar);
        return null;
      }
    }
    content = doResourceListJar(uaJar, fpRessources, content, filter);
    if (fFolder == null) {
      return content;
    }
    copyFromJarToFolderWithList(uaJar, fpRessources, content, fFolder);
    return content;
  }

  /**
   * store a resource found on classpath to a file in the given folder with same filename
   *
   * @param inPrefix a subtree found in classpath
   * @param inFile   the filename combined with the prefix on classpath
   * @param outDir   a folder where to export
   * @return success
   */
  public static boolean extractResourceToFile(String inPrefix, String inFile, File outDir) {
    return extractResourceToFile(inPrefix, inFile, outDir, "");
  }

  /**
   * store a resource found on classpath to a file in the given folder
   *
   * @param inPrefix a subtree found in classpath
   * @param inFile   the filename combined with the prefix on classpath
   * @param outDir   a folder where to export
   * @param outFile  the filename for export
   * @return success
   */
  public static boolean extractResourceToFile(String inPrefix, String inFile, File outDir, String outFile) {
    InputStream aIS;
    FileOutputStream aFileOS;
    String content = inPrefix + "/" + inFile;
    try {
      content = runningWindows ? content.replace("\\", "/") : content;
      if (!content.startsWith("/")) {
        content = "/" + content;
      }
      aIS = (InputStream) clsRef.getResourceAsStream(content);
      if (aIS == null) {
        File fInFile = new File(content);
        if (!fInFile.exists()) {
          throw new IOException(String.format("resource not accessible: %s", content));
        }
        aIS = new FileInputStream(fInFile);
      }
      File out = outFile.isEmpty() ? new File(outDir, inFile) : new File(outDir, outFile);
      if (!out.getParentFile().exists()) {
        out.getParentFile().mkdirs();
      }
      aFileOS = new FileOutputStream(out);
      copy(aIS, aFileOS);
      aIS.close();
      aFileOS.close();
    } catch (Exception ex) {
      log(-1, "extractResourceToFile: %s\n%s", content, ex);
      return false;
    }
    return true;
  }

  /**
   * store the content of a resource found on classpath in the returned string
   *
   * @param inPrefix a subtree from root found in classpath (leading /)
   * @param inFile   the filename combined with the prefix on classpath
   * @param encoding
   * @return file content
   */
  public static String extractResourceToString(String inPrefix, String inFile, String encoding) {
    InputStream aIS = null;
    String out = null;
    String content = inPrefix + "/" + inFile;
    if (!content.startsWith("/")) {
      content = "/" + content;
    }
    try {
      content = runningWindows ? content.replace("\\", "/") : content;
      aIS = (InputStream) clsRef.getResourceAsStream(content);
      if (aIS == null) {
        throw new IOException("resource not accessible");
      }
      if (encoding == null) {
        encoding = "UTF-8";
        out = new String(copy(aIS));
      } else if (encoding.isEmpty()) {
        out = new String(copy(aIS), "UTF-8");
      } else {
        out = new String(copy(aIS), encoding);
      }
      aIS.close();
      aIS = null;
    } catch (Exception ex) {
      log(-1, "extractResourceToString as %s from:\n%s\n%s", encoding, content, ex);
    }
    try {
      if (aIS != null) {
        aIS.close();
      }
    } catch (Exception ex) {
    }
    return out;
  }

  public static URL resourceLocation(String folderOrFile) {
    log(lvl, "resourceLocation: (%s) %s", clsRef, folderOrFile);
    if (!folderOrFile.startsWith("/")) {
      folderOrFile = "/" + folderOrFile;
    }
    return clsRef.getResource(folderOrFile);
  }

  private static List<String> resourceList(String folder, FilenameFilter filter) {
    List<String> files = new ArrayList<String>();
    if (!folder.startsWith("/")) {
      folder = "/" + folder;
    }
    URL uFolder = resourceLocation(folder);
    File fFolder = null;
    if (uFolder == null) {
      fFolder = new File(folder);
      if (fFolder.exists()) {
        files = doResourceListFolder(fFolder, files, filter);
      } else {
        log(lvl, "resourceList: not found: %s", folder);
      }
      return files;
    }
    try {
      uFolder = new URL(uFolder.toExternalForm().replaceAll(" ", "%20"));
    } catch (Exception ex) {
    }
    URL uContentList = clsRef.getResource(folder + "/" + fpContent);
    if (uContentList != null) {
      return doResourceListWithList(folder, files, filter);
    }
    try {
      fFolder = new File(uFolder.toURI());
      log(lvl, "resourceList: having folder: %s", fFolder);
      files.add(fFolder.getPath());
      files = doResourceListFolder(fFolder, files, filter);
      files.remove(0);
      return files;
    } catch (Exception ex) {
      if (!"jar".equals(uFolder.getProtocol())) {
        log(lvl, "resourceList:\n%s", folder);
        log(-1, "resourceList: URL neither folder nor jar:\n%s", ex);
        return null;
      }
    }
    String[] parts = uFolder.getPath().split("!");
    if (parts.length < 2 || !parts[0].startsWith("file:")) {
      log(lvl, "resourceList:\n%s", folder);
      log(-1, "resourceList: not a valid jar URL: " + uFolder.getPath());
      return null;
    }
    String fpFolder = parts[1];
    log(lvl, "resourceList: having jar: %s", uFolder);
    return doResourceListJar(uFolder, fpFolder, files, filter);
  }

  /**
   * write the list as it is produced by calling extractResourcesToFolder to the given file with system line
   * separator<br>
   * non-compact format: every file with full path
   *
   * @param folder path of the subtree relative to root with leading /
   * @param target the file to write the list (if null, only list - no file)
   * @param filter implementation of interface FilenameFilter or null for no filtering
   * @return success
   */
  public static String[] resourceListAsFile(String folder, File target, FilenameFilter filter) {
    String content = resourceListAsString(folder, filter);
    if (content == null) {
      log(-1, "resourceListAsFile: did not work: %s", folder);
      return null;
    }
    if (target != null) {
      try {
        FileManager.deleteFileOrFolder(target.getAbsolutePath());
        target.getParentFile().mkdirs();
        PrintWriter aPW = new PrintWriter(target);
        aPW.write(content);
        aPW.close();
      } catch (Exception ex) {
        log(-1, "resourceListAsFile: %s:\n%s", target, ex);
      }
    }
    return content.split(System.getProperty("line.separator"));
  }

  /**
   * write the list as it is produced by calling extractResourcesToFolder to the given file with system line
   * separator<br>
   * compact sikulixcontent format
   *
   * @param folder       path of the subtree relative to root with leading /
   * @param targetFolder the folder where to store the file sikulixcontent (if null, only list - no export)
   * @param filter       implementation of interface FilenameFilter or null for no filtering
   * @return success
   */
  public static String[] resourceListAsSikulixContent(String folder, File targetFolder, FilenameFilter filter) {
    List<String> contentList = resourceList(folder, filter);
    if (contentList == null) {
      log(-1, "resourceListAsSikulixContent: did not work: %s", folder);
      return null;
    }
    File target = null;
    String arrString[] = new String[contentList.size()];
    try {
      PrintWriter aPW = null;
      if (targetFolder != null) {
        target = new File(targetFolder, fpContent);
        FileManager.deleteFileOrFolder(target);
        target.getParentFile().mkdirs();
        aPW = new PrintWriter(target);
      }
      int n = 0;
      for (String line : contentList) {
        arrString[n++] = line;
        if (targetFolder != null) {
          aPW.println(line);
        }
      }
      if (targetFolder != null) {
        aPW.close();
      }
    } catch (Exception ex) {
      log(-1, "resourceListAsFile: %s:\n%s", target, ex);
    }
    return arrString;
  }

  /**
   * write the list as it is produced by calling extractResourcesToFolder to the given file with system line
   * separator<br>
   * compact sikulixcontent format
   *
   * @param aJar         absolute path to an existing jar or a string identifying the jar on classpath (no leading /)
   * @param folder       path of the subtree relative to root with leading /
   * @param targetFolder the folder where to store the file sikulixcontent (if null, only list - no export)
   * @param filter       implementation of interface FilenameFilter or null for no filtering
   * @return success
   */
  public static String[] resourceListAsSikulixContentFromJar(String aJar, String folder, File targetFolder, FilenameFilter
      filter) {
    List<String> contentList = extractResourcesToFolderFromJar(aJar, folder, null, filter);
    if (contentList == null || contentList.size() == 0) {
      log(-1, "resourceListAsSikulixContentFromJar: did not work: %s", folder);
      return null;
    }
    File target = null;
    String arrString[] = new String[contentList.size()];
    try {
      PrintWriter aPW = null;
      if (targetFolder != null) {
        target = new File(targetFolder, fpContent);
        FileManager.deleteFileOrFolder(target);
        target.getParentFile().mkdirs();
        aPW = new PrintWriter(target);
      }
      int n = 0;
      for (String line : contentList) {
        arrString[n++] = line;
        if (targetFolder != null) {
          aPW.println(line);
        }
      }
      if (targetFolder != null) {
        aPW.close();
      }
    } catch (Exception ex) {
      log(-1, "resourceListAsFile: %s:\n%s", target, ex);
    }
    return arrString;
  }

  /**
   * write the list produced by calling extractResourcesToFolder to the returned string with system line separator<br>
   * non-compact format: every file with full path
   *
   * @param folder path of the subtree relative to root with leading /
   * @param filter implementation of interface FilenameFilter or null for no filtering
   * @return the resulting string
   */
  public static String resourceListAsString(String folder, FilenameFilter filter) {
    return resourceListAsString(folder, filter, null);
  }

  /**
   * write the list produced by calling extractResourcesToFolder to the returned string with given separator<br>
   * non-compact format: every file with full path
   *
   * @param folder    path of the subtree relative to root with leading /
   * @param filter    implementation of interface FilenameFilter or null for no filtering
   * @param separator to be used to separate the entries
   * @return the resulting string
   */
  public static String resourceListAsString(String folder, FilenameFilter filter, String separator) {
    List<String> aList = resourceList(folder, filter);
    if (aList == null) {
      return null;
    }
    if (separator == null) {
      separator = System.getProperty("line.separator");
    }
    String out = "";
    String subFolder = "";
    if (aList != null && aList.size() > 0) {
      for (String eFile : aList) {
        if (eFile == null) {
          continue;
        }
        if (eFile.endsWith("/")) {
          subFolder = eFile.substring(0, eFile.length() - 1);
          continue;
        }
        if (!subFolder.isEmpty()) {
          eFile = new File(subFolder, eFile).getPath();
        }
        out += eFile.replace("\\", "/") + separator;
      }
    }
    return out;
  }

  private static List<String> doResourceListFolder(File fFolder, List<String> files, FilenameFilter filter) {
    int localLevel = testing ? lvl : lvl + 1;
    String subFolder = "";
    if (fFolder.isDirectory()) {
      if (files.size() > 0 && !FileManager.pathEquals(fFolder.getPath(), files.get(0))) {
        subFolder = fFolder.getPath().substring(files.get(0).length() + 1).replace("\\", "/") + "/";
        if (filter != null && !filter.accept(new File(files.get(0), subFolder), "")) {
          return files;
        }
      } else {
        logp(localLevel, "scanning folder:\n%s", fFolder);
        subFolder = "/";
        files.add(subFolder);
      }
      String[] subList = fFolder.list();
      for (String entry : subList) {
        File fEntry = new File(fFolder, entry);
        if (fEntry.isDirectory()) {
          files.add(fEntry.getAbsolutePath().substring(1 + files.get(0).length()).replace("\\", "/") + "/");
          doResourceListFolder(fEntry, files, filter);
          files.add(subFolder);
        } else {
          if (filter != null && !filter.accept(fFolder, entry)) {
            continue;
          }
          logp(localLevel, "from %s adding: %s", (subFolder.isEmpty() ? "." : subFolder), entry);
          files.add(fEntry.getAbsolutePath().substring(1 + fFolder.getPath().length()));
        }
      }
    }
    return files;
  }

  public static List<String> doResourceListWithList(String folder, List<String> files, FilenameFilter filter) {
    String content = extractResourceToString(folder, fpContent, "");
    String[] contentList = content.split(content.indexOf("\r") != -1 ? "\r\n" : "\n");
    if (filter == null) {
      files.addAll(Arrays.asList(contentList));
    } else {
      for (String fpFile : contentList) {
        if (filter.accept(new File(fpFile), "")) {
          files.add(fpFile);
        }
      }
    }
    return files;
  }

  private static List<String> doResourceListJar(URL uJar, String fpResource, List<String> files, FilenameFilter filter) {
    ZipInputStream zJar;
    String fpJar = uJar.getPath().split("!")[0];
    int localLevel = testing ? lvl : lvl + 1;
    String fileSep = "/";
    if (!fpJar.endsWith(".jar")) {
      return files;
    }
    logp(localLevel, "scanning jar:\n%s", uJar);
    fpResource = (fpResource.startsWith("/") ? fpResource.substring(1) : fpResource) + "/";
    File fFolder = new File(fpResource);
    File fSubFolder = null;
    ZipEntry zEntry;
    String subFolder = "";
    boolean skip = false;
    try {
      zJar = new ZipInputStream(new URL(fpJar).openStream());
      while ((zEntry = zJar.getNextEntry()) != null) {
        if (zEntry.getName().endsWith("/")) {
          continue;
        }
        String zePath = zEntry.getName();
        if (zePath.startsWith(fpResource)) {
//          if (fpResource.length()  == zePath.length()) {
//            files.add(zePath);
//            return files;
//          }
          String zeName = zePath.substring(fpResource.length());
          int nSep = zeName.lastIndexOf(fileSep);
          String zefName = zeName.substring(nSep + 1, zeName.length());
          String zeSub = "";
          if (nSep > -1) {
            zeSub = zeName.substring(0, nSep + 1);
            if (!subFolder.equals(zeSub)) {
              subFolder = zeSub;
              fSubFolder = new File(fFolder, subFolder);
              skip = false;
              if (filter != null && !filter.accept(fSubFolder, "")) {
                skip = true;
                continue;
              }
              files.add(zeSub);
            }
            if (skip) {
              continue;
            }
          } else {
            if (!subFolder.isEmpty()) {
              subFolder = "";
              fSubFolder = fFolder;
              files.add("/");
            }
          }
          if (filter != null && !filter.accept(fSubFolder, zefName)) {
            continue;
          }
          files.add(zefName);
          logp(localLevel, "from %s adding: %s", (zeSub.isEmpty() ? "." : zeSub), zefName);
        }
      }
    } catch (Exception ex) {
      log(-1, "doResourceListJar: %s", ex);
      return files;
    }
    return files;
  }

  public static List<String> listFilesInJar(URL uJar) {
    ZipInputStream zJar;
    String fpJar = uJar.getPath().split("!")[0];
    int localLevel = testing ? lvl : lvl + 1;
    String fileSep = "/";
    if (!fpJar.endsWith(".jar")) {
      return null;
    }
    logp(localLevel, "listFilesInJar: scanning jar:\n%s", uJar);
    List<String> files = new ArrayList<>();
    ZipEntry zEntry;
    try {
      zJar = new ZipInputStream(new URL(fpJar).openStream());
      while ((zEntry = zJar.getNextEntry()) != null) {
        if (zEntry.getName().endsWith("/")) {
          continue;
        }
        String zePath = zEntry.getName();
        files.add(zePath);
        logp(localLevel, "listFilesInJar: adding: %s", zePath);
      }
    } catch (Exception ex) {
      log(-1, "listFilesInJar: %s", ex);
      return files;
    }
    return files;
  }

  private static boolean copyFromJarToFolderWithList(URL uJar, String fpRessource, List<String> files, File fFolder) {
    if (files == null || files.isEmpty()) {
      log(lvl, "copyFromJarToFolderWithList: list of files is empty");
      return false;
    }
    String fpJar = uJar.getPath().split("!")[0];
    if (!fpJar.endsWith(".jar")) {
      return false;
    }
    int localLevel = testing ? lvl : lvl + 1;
    logp(localLevel, "scanning jar:\n%s", uJar);
    fpRessource = fpRessource.startsWith("/") ? fpRessource.substring(1) : fpRessource;

    String subFolder = "";

    int maxFiles = files.size() - 1;
    int nFiles = 0;

    ZipEntry zEntry;
    ZipInputStream zJar;
    String zPath;
    int prefix = fpRessource.length();
    fpRessource += !fpRessource.isEmpty() ? "/" : "";
    String current = "/";
    boolean shouldStop = false;
    try {
      zJar = new ZipInputStream(new URL(fpJar).openStream());
      while ((zEntry = zJar.getNextEntry()) != null) {
        zPath = zEntry.getName();
        if (zPath.endsWith("/")) {
          continue;
        }
        while (current.endsWith("/")) {
          if (nFiles > maxFiles) {
            shouldStop = true;
            break;
          }
          subFolder = current.length() == 1 ? "" : current;
          current = files.get(nFiles++);
          if (!current.endsWith("/")) {
            current = fpRessource + subFolder + current;
            break;
          }
        }
        if (shouldStop) {
          break;
        }
        if (zPath.startsWith(current)) {
          if (zPath.length() == fpRessource.length() - 1) {
            log(-1, "extractResourcesToFolderFromJar: only ressource folders allowed - use filter");
            return false;
          }
          logp(localLevel, "copying: %s", zPath);
          File out = new File(fFolder, zPath.substring(prefix));
          if (!out.getParentFile().exists()) {
            out.getParentFile().mkdirs();
          }
          FileOutputStream aFileOS = new FileOutputStream(out);
          copy(zJar, aFileOS);
          aFileOS.close();
          if (nFiles > maxFiles) {
            break;
          }
          current = files.get(nFiles++);
          if (!current.endsWith("/")) {
            current = fpRessource + subFolder + current;
          }
        }
      }
      zJar.close();
    } catch (Exception ex) {
      log(-1, "doResourceListJar: %s", ex);
      return false;
    }
    return true;
  }
  //</editor-fold>

  //<editor-fold desc="30 Options handling">
  public static void show() {
    info("***** show environment for %s (%s)", Commons.getSXVersion(), Commons.getSxBuildStamp());
    info("running as: %s (%s)", getMainClassLocation(), getStartClass().getCanonicalName());
    info("running on: %s", Commons.getOSInfo());
    info("running Java: %s", Commons.getJavaInfo());
    info("java.io.tmpdir: %s", Commons.getTempFolder());
    info("app data folder: %s", Commons.getAppDataPath());
    info("work dir: %s", Commons.getWorkDir());
    info("user.home: %s", Commons.getUserHome());
    if (Debug.isGlobalDebug() || isJythonReady()) {
//      dumpClassPath("sikulix");
      if (isJythonReady()) {
        int saveLvl = Debug.getDebugLevel();
        Debug.setDebugLevel(3);
        Commons.runFunctionScriptingSupport("showSysPath", null);
        Screen.showMonitors();
        Debug.setDebugLevel(saveLvl);
      }
    }
    info("***** show environment end");
  }
  //</editor-fold>

  //<editor-fold desc="80 image handling">

  public static BufferedImage resizeImage(BufferedImage originalImage, int width, int height) {
    final AffineTransform af = new AffineTransform();
    af.scale((double) width / originalImage.getWidth(),
        (double) height / originalImage.getHeight());
    final AffineTransformOp operation = new AffineTransformOp(
        af, AffineTransformOp.TYPE_BILINEAR);
    BufferedImage rescaledImage = new BufferedImage(width, height,
        BufferedImage.TYPE_INT_ARGB);
    rescaledImage = operation.filter(originalImage, rescaledImage);
    return rescaledImage;
  }

  /**
   * Available resize interpolation algorithms
   */
  public enum Interpolation {
    NEAREST(Imgproc.INTER_NEAREST),
    LINEAR(Imgproc.INTER_LINEAR),
    CUBIC(Imgproc.INTER_CUBIC),
    AREA(Imgproc.INTER_AREA),
    LANCZOS4(Imgproc.INTER_LANCZOS4),
    LINEAR_EXACT(Imgproc.INTER_LINEAR_EXACT),
    MAX(Imgproc.INTER_MAX);

    private int value;

    Interpolation(int value) {
      this.value = value;
    }
  }

  /**
   * resize the given image with factor using OpenCV ImgProc.resize()
   * <p>
   * Uses CUBIC as the interpolation algorithm.
   *
   * @param bimg   given image
   * @param factor resize factor
   * @return a new BufferedImage resized (width*factor, height*factor)
   */
  public static BufferedImage resize(BufferedImage bimg, float factor) {
    return resize(bimg, factor, Interpolation.CUBIC);
  }

  /**
   * resize the given image with factor using OpenCV ImgProc.resize()
   *
   * @param bimg          given image
   * @param factor        resize factor
   * @param interpolation algorithm used for pixel interpolation
   * @return a new BufferedImage resized (width*factor, height*factor)
   */
  public static BufferedImage resize(BufferedImage bimg, float factor, Interpolation interpolation) {
    return getBufferedImage(cvResize(bimg, factor, interpolation));
  }

  /**
   * resize the given image (as cvMat in place) with factor using OpenCV ImgProc.resize()<br>
   * <p>
   * Uses CUBIC as the interpolation algorithm.
   *
   * @param mat    given image as cvMat
   * @param factor resize factor
   */
  public static void resize(Mat mat, float factor) {
    resize(mat, factor, Interpolation.CUBIC);
  }

  /**
   * resize the given image (as cvMat in place) with factor using OpenCV ImgProc.resize()<br>
   *
   * @param mat           given image as cvMat
   * @param factor        resize factor
   * @param interpolation algorithm used for pixel interpolation.
   */
  public static void resize(Mat mat, float factor, Interpolation interpolation) {
    cvResize(mat, factor, interpolation);
  }

  private static Mat cvResize(BufferedImage bimg, double rFactor, Interpolation interpolation) {
    Mat mat = makeMat(bimg);
    cvResize(mat, rFactor, interpolation);
    return mat;
  }

  private static void cvResize(Mat mat, double rFactor, Interpolation interpolation) {
    int newW = (int) (rFactor * mat.width());
    int newH = (int) (rFactor * mat.height());
    Imgproc.resize(mat, mat, new Size(newW, newH), 0, 0, interpolation.value);
  }

  public static Mat getNewMat() {
    return new Mat();
  }

  public static Mat getNewMat(Size size, int type, int fill) {
    switch (type) {
      case 1:
        type = CvType.CV_8UC1;
        break;
      case 3:
        type = CvType.CV_8UC3;
        break;
      case 4:
        type = CvType.CV_8UC4;
        break;
      default:
        type = -1;
    }
    if (type < 0) {
      return new Mat();
    }
    Mat result;
    if (fill < 0) {
      result = new Mat(size, type);
    } else {
      result = new Mat(size, type, new Scalar(fill));
    }
    return result;
  }

  public static List<Mat> getMatList(BufferedImage bImg) {
    byte[] data = ((DataBufferByte) bImg.getRaster().getDataBuffer()).getData();
    Mat aMat = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC4);
    aMat.put(0, 0, data);
    List<Mat> mats = new ArrayList<Mat>();
    Core.split(aMat, mats);
    return mats;
  }

  public static BufferedImage deepCopySameType(BufferedImage src) {
    BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), src.getType());
    Graphics2D g = dst.createGraphics();
    try { g.drawImage(src, 0, 0, null); }
    finally { g.dispose(); }
    return dst;
  }

  public static Mat makeMat(BufferedImage bImg) {
    return makeMat(bImg, true);
  }

  /**
   * #444: a view produced by {@link BufferedImage#getSubimage} shares its
   * parent's DataBuffer and only differs by a raster offset. The raw
   * {@code getDataBuffer().getData()} reads below ignore that offset and
   * consume the PARENT from index 0 — so a bottom-of-window ROI quietly
   * turns into the top-of-window band of the same width. That is how a
   * status bar came back reading as a title bar. Compact rasters (the
   * everyday case) are left strictly on the fast path.
   */
  private static boolean hasCompactRaster(BufferedImage bImg) {
    WritableRaster r = bImg.getRaster();
    return r.getSampleModelTranslateX() == 0
        && r.getSampleModelTranslateY() == 0
        && r.getMinX() == 0
        && r.getMinY() == 0
        && r.getDataBuffer().getSize()
           == r.getWidth() * r.getHeight() * r.getNumDataElements();
  }

  private static BufferedImage compactCopy(BufferedImage bImg) {
    BufferedImage copy = new BufferedImage(bImg.getWidth(), bImg.getHeight(), bImg.getType());
    Graphics2D g = copy.createGraphics();
    g.drawImage(bImg, 0, 0, null);
    g.dispose();
    return copy;
  }

  public static Mat makeMat(BufferedImage bImg, boolean asBGR) {
    // Only the typed branches below read the DataBuffer raw; TYPE_CUSTOM goes
    // through getMatList and is left untouched here (out of this fix's scope).
    if (bImg.getType() != BufferedImage.TYPE_CUSTOM && !hasCompactRaster(bImg)) {
      bImg = compactCopy(bImg);
    }
    if (bImg.getType() == BufferedImage.TYPE_INT_RGB) {
      int[] data = ((DataBufferInt) bImg.getRaster().getDataBuffer()).getData();
      ByteBuffer byteBuffer = ByteBuffer.allocate(data.length * 4);
      IntBuffer intBuffer = byteBuffer.asIntBuffer();
      intBuffer.put(data);
      Mat aMat = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC4);
      aMat.put(0, 0, byteBuffer.array());
      Mat oMatBGR = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC3);
      Mat oMatA = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC1);
      List<Mat> mixIn = new ArrayList<Mat>(Arrays.asList(new Mat[]{aMat}));
      List<Mat> mixOut = new ArrayList<Mat>(Arrays.asList(new Mat[]{oMatA, oMatBGR}));
      //A 0 - R 1 - G 2 - B 3 -> A 0 - B 1 - G 2 - R 3
      Core.mixChannels(mixIn, mixOut, new MatOfInt(0, 0, 1, 3, 2, 2, 3, 1));
      return oMatBGR;
    } else if (bImg.getType() == BufferedImage.TYPE_3BYTE_BGR) {
      byte[] data = ((DataBufferByte) bImg.getRaster().getDataBuffer()).getData();
      Mat aMatBGR = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC3);
      aMatBGR.put(0, 0, data);
      return aMatBGR;
    } else if (bImg.getType() == BufferedImage.TYPE_BYTE_INDEXED
        || bImg.getType() == BufferedImage.TYPE_BYTE_BINARY) {
      String bImgType = "BYTE_BINARY";
      if (bImg.getType() == BufferedImage.TYPE_BYTE_INDEXED) {
        bImgType = "BYTE_INDEXED";
      }
      BufferedImage bimg3b = new BufferedImage(bImg.getWidth(), bImg.getHeight(), BufferedImage.TYPE_3BYTE_BGR);
      Graphics graphics = bimg3b.getGraphics();
      graphics.drawImage(bImg, 0, 0, null);
      byte[] data = ((DataBufferByte) bimg3b.getRaster().getDataBuffer()).getData();
      Mat aMatBGR = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC3);
      aMatBGR.put(0, 0, data);
      return aMatBGR;
    } else if (bImg.getType() == BufferedImage.TYPE_4BYTE_ABGR
        || bImg.getType() == BufferedImage.TYPE_CUSTOM) {
      List<Mat> mats = getMatList(bImg);
      Size size = mats.get(0).size();
      if (!asBGR || bImg.getType() == BufferedImage.TYPE_4BYTE_ABGR) {
        Mat mBGRA = getNewMat(size, 4, -1);
        mats.add(mats.remove(0));
        Core.merge(mats, mBGRA);
        return mBGRA;
      } else {
        Mat mBGR = getNewMat(size, 3, -1);
        mats.remove(0);
        Core.merge(mats, mBGR);
        return mBGR;
      }
    } else if (bImg.getType() == BufferedImage.TYPE_BYTE_GRAY) {
      byte[] data = ((DataBufferByte) bImg.getRaster().getDataBuffer()).getData();
      Mat aMat = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC1);
      aMat.put(0, 0, data);
      return aMat;
    } else if (bImg.getType() == BufferedImage.TYPE_BYTE_BINARY) {
      BufferedImage bimg3b = new BufferedImage(bImg.getWidth(), bImg.getHeight(), BufferedImage.TYPE_3BYTE_BGR);
      Graphics graphics = bimg3b.getGraphics();
      graphics.drawImage(bImg, 0, 0, null);
      byte[] data = ((DataBufferByte) bimg3b.getRaster().getDataBuffer()).getData();
      Mat aMatBGR = new Mat(bImg.getHeight(), bImg.getWidth(), CvType.CV_8UC3);
      aMatBGR.put(0, 0, data);
      return aMatBGR;
    } else {
      error("makeMat: BufferedImage: type not supported: %d --- please report this problem", bImg.getType());
    }
    return getNewMat();
  }

  public final static String PNG = "png";
  public final static String dotPNG = "." + PNG;

  public static BufferedImage getBufferedImage(Mat mat) {
    return getBufferedImage(mat, dotPNG);
  }

  public static BufferedImage getBufferedImage(Mat mat, String type) {
    if (SX.isNull(mat)) {
      mat = getNewMat();
    }
    // Fast path: direct pixel copy from the OpenCV Mat into the BufferedImage's
    // DataBuffer. The previous implementation did a full PNG encode + decode
    // (Imgcodecs.imencode → ImageIO.read) just to change container format,
    // which dominated the OCR optimize() pipeline at ~250-500ms per call on
    // 4K images. Direct memcpy is ~10-30ms.
    //
    // We cover the channel layouts that actually appear in the OCR pipeline
    // (1 = grayscale, 3 = BGR after cvtColor). For exotic Mat layouts we fall
    // back to the legacy PNG round-trip so behaviour stays identical.
    int channels = mat.channels();
    int width = mat.cols();
    int height = mat.rows();
    if (width > 0 && height > 0 && (channels == 1 || channels == 3)) {
      int bImgType = (channels == 1)
          ? BufferedImage.TYPE_BYTE_GRAY
          : BufferedImage.TYPE_3BYTE_BGR;
      BufferedImage fast = new BufferedImage(width, height, bImgType);
      byte[] data = ((DataBufferByte) fast.getRaster().getDataBuffer()).getData();
      mat.get(0, 0, data);
      return fast;
    }
    // Fallback (4-channel BGRA, 16-bit, float Mats, …): PNG round-trip.
    BufferedImage bImg = null;
    MatOfByte bytemat = new MatOfByte();
    Imgcodecs.imencode(type, mat, bytemat);
    byte[] bytes = bytemat.toArray();
    InputStream in = new ByteArrayInputStream(bytes);
    try {
      bImg = ImageIO.read(in);
    } catch (IOException ex) {
      error("getBufferedImage: %s error(%s)", mat, ex.getMessage());
    }
    return bImg;
  }
  //</editor-fold>

  //<editor-fold defaultstate="collapsed" desc="85 runcmd">
  public final static String runCmdError = "*****error*****";
  private static String lastResult = "";

  public static String arrayToQuotedString(String[] args) {
    String ret = "";
    for (String s : args) {
      if (s.contains(" ")) {
        s = "\"" + s + "\"";
      }
      ret += s + " ";
    }
    return ret;
  }

  /**
   * run a system command finally using Java::Runtime.getRuntime().exec(args) and waiting for completion
   *
   * @param
   * cmd the command as it would be given on command line, quoting is preserved
   * @return the output produced by the command (sysout [+ "*** error ***" + syserr] if the syserr part is present, the
   * command might have failed
   */
  public static String runcmd(String cmd) {
    return runcmd(new String[]{cmd});
  }

  /**
   * run a system command finally using Java::Runtime.getRuntime().exec(args) and waiting for completion
   *
   * @param args the command as it would be given on command line splitted into the space devided parts, first part is
   *             the command, the rest are parameters and their values
   * @return the output produced by the command (sysout [+ "*** error ***" + syserr] if the syserr part is present, the
   * command might have failed
   */
  public static String runcmd(String args[]) {
    if (args.length == 0) {
      return "";
    }
    String NL = System.lineSeparator();
    boolean silent = false;
    if (args.length == 1) {
      String separator = "\"";
      ArrayList<String> argsx = new ArrayList<String>();
      StringTokenizer toks;
      String tok;
      String cmd = args[0];
      if (Settings.isWindows()) {
        cmd = cmd.replaceAll("\\\\ ", "%20;");
      }
      toks = new StringTokenizer(cmd);
      while (toks.hasMoreTokens()) {
        tok = toks.nextToken(" ");
        if (tok.length() == 0) {
          continue;
        }
        if (separator.equals(tok)) {
          continue;
        }
        if (tok.startsWith(separator)) {
          if (tok.endsWith(separator)) {
            tok = tok.substring(1, tok.length() - 1);
          } else {
            tok = tok.substring(1);
            tok += toks.nextToken(separator);
          }
        }
        argsx.add(tok.replaceAll("%20;", " "));
      }
      args = argsx.toArray(new String[0]);
    }
    if (args[0].startsWith("!")) {
      silent = true;
      args[0] = args[0].substring(1);
    }
    if (args[0].startsWith("#")) {
      String pgm = args[0].substring(1);
      args[0] = (new File(pgm)).getAbsolutePath();
      runcmd(new String[]{"chmod", "ugo+x", args[0]});
    }
    String result = "";
    String error = runCmdError + NL;
    String errorOut = "";
    boolean hasError = false;
    int retVal;
    try {
      if (!silent) {
        if (lvl <= Debug.getDebugLevel()) {
          log(lvl, arrayToQuotedString(args));
        } else {
          Debug.info("runcmd: " + arrayToQuotedString(args));
        }
      }
      //TODO use ProcessRunner
      Process process = Runtime.getRuntime().exec(args);
      BufferedReader stdInput = new BufferedReader(new InputStreamReader(process.getInputStream()));
      BufferedReader stdError = new BufferedReader(new InputStreamReader(process.getErrorStream()));
      String s;
      while ((s = stdInput.readLine()) != null) {
        if (!s.isEmpty()) {
          result += s + NL;
        }
      }
      while ((s = stdError.readLine()) != null) {
        if (!s.isEmpty()) {
          errorOut += s + NL;
        }
      }
      if (!errorOut.isEmpty()) {
        error = error + errorOut;
        hasError = true;
      }
      process.waitFor();
      retVal = process.exitValue();
      process.destroy();
    } catch (Exception e) {
      log(-1, "fatal error: " + e);
      result = String.format(error + "%s", e);
      retVal = 9999;
      hasError = true;
    }
    if (hasError) {
      result += error;
    }
    lastResult = result;
    return String.format("%d%s%s", retVal, NL, result);
  }

  public static String getLastCommandResult() {
    return lastResult;
  }
  //</editor-fold>

  //<editor-fold desc="90 reflections">
  public static Object runFunctionScriptingSupport(String function, Object[] args) {
    return runFunctionScriptingSupport(null, function, args);
  }

  public static Object runFunctionScriptingSupport(Object reference, String function, Object[] args) {
    Class<?> classSup = null;
    if (reference == null || (reference instanceof String && ((String) reference).contains("org.python"))) {
      try {
        classSup = Class.forName("org.sikuli.support.runnerSupport.JythonSupport");
      } catch (ClassNotFoundException e) {
        terminate(999, "Commons: JythonSupport: %s", e.getMessage());
      }
    } else if (reference instanceof String && ((String) reference).contains("org.jruby")) {
      try {
        classSup = Class.forName("org.sikuli.support.runnerSupport.JRubySupport");
      } catch (ClassNotFoundException e) {
        terminate(999, "Commons: JRubySupport: %s", e.getMessage());
      }
    } else {
      terminate(999, "Commons: ScriptingSupport: not supported: %s", reference);
    }
    Object returnSup = null;
    String error = "";
    Object instanceSup = null;
    Method method = null;
    try {
      instanceSup = classSup.getMethod("get", (Class<?>[]) null).invoke(null, (Object[]) null);
      if (args == null) {
        method = classSup.getMethod(function, (Class<?>[]) null);
        returnSup = method.invoke(instanceSup);
      } else {
        method = classSup.getMethod(function, args.getClass());
        returnSup = method.invoke(instanceSup, new Object[]{ args });
      }
    } catch (NoSuchMethodException e) {
      error = e.toString();
    } catch (IllegalAccessException e) {
      error = e.toString();
    } catch (InvocationTargetException e) {
      error = e.toString();
    } catch (IllegalArgumentException e) {
      error = e.toString();
    }
    if (!error.isEmpty()) {
      terminate(999, "Commons: runScriptingSupportFunction(%s, %s, %s): %s",
          instanceSup, method, args, error);
    }
    return returnSup;
  }
  //</editor-fold>

  //<editor-fold desc="99 stuff">
  public static void pause(int time) {
    try {
      Thread.sleep(time);
    } catch (InterruptedException ex) {
    }
  }

  public static void pause(float time) {
    try {
      Thread.sleep((int) (time * 1000));
    } catch (InterruptedException ex) {
    }
  }

  public static void browse(String url) {
    if (Desktop.isDesktopSupported()) {
      try {
        Desktop.getDesktop().browse(new URI(url));
      } catch (IOException e) {
      } catch (URISyntaxException e) {
      }
    }
  }

  public static boolean parmsValid(Object... parms) {
    boolean success = true;
    for (Object parm : parms) {
      if (null == parm) {
        success = false;
      } else if (parm instanceof String && ((String) parm).isEmpty()) {
        success = false;
      }
    }
    if (!success) {
      error("Parameters not valid!");
      return false;
    }
    return true;
  }

  public static int getStringAsInteger(String pVal, Integer nDefault) {
    int nVal = nDefault;
    try {
      nVal = Integer.decode(pVal);
    } catch (Exception ex) {
    }
    return nVal;
  }

  public static int getStringAsInteger(String pVal) {
    return getStringAsInteger(pVal, 0);
  }

  public static int[] reverseIntArray(int[] anArray) {
    for (int i = 0; i < anArray.length / 2; i++) {
      int temp = anArray[i];
      anArray[i] = anArray[anArray.length - i - 1];
      anArray[anArray.length - i - 1] = temp;
    }
    return anArray;
  }

  public static Object[] reverseArray(Object[] anArray) {
    for (int i = 0; i < anArray.length / 2; i++) {
      Object temp = (Object) anArray[i];
      anArray[i] = anArray[anArray.length - i - 1];
      anArray[anArray.length - i - 1] = temp;
    }
    return anArray;
  }

  public static boolean isOdd(int number) {
    return number % 2 == 0;
  }
  //</editor-fold>
}
