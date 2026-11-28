/*
 * Copyright (c) 2010-2021, sikuli.org, sikulix.com - MIT license
 */

package org.sikuli.ide;

import org.apache.commons.cli.CommandLine;
import org.sikuli.basics.*;
import org.sikuli.natives.MacPermissions;
import org.sikuli.script.SX;
import org.sikuli.support.FileManager;
import org.sikuli.script.SikuliXception;
import org.sikuli.support.runner.IRunner;
import org.sikuli.support.runner.Runner;
import org.sikuli.support.Commons;

import com.formdev.flatlaf.FlatLaf;
import org.sikuli.ide.theme.OculixDarkLaf;
import org.sikuli.ide.theme.OculixFonts;
import org.sikuli.ide.theme.OculixLightLaf;
import org.sikuli.idesupport.CommandArgs;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.sikuli.idesupport.CommandArgsEnum.*;
import static org.sikuli.support.ide.SikuliIDEI18N._I;

public class Sikulix {

  static OculixSplash ideSplash = null;
  static int waitStart = 0;

  /** The window and taskbar icon of the IDE, read at start-up; null when it could not be read. */
  static java.awt.Image ideIcon = null;

  private static java.awt.Image readIdeIcon() {
    try {
      return javax.imageio.ImageIO.read(Sikulix.class.getResource("/icons/gecko_cyclope_icon_256.png"));
    } catch (IOException | RuntimeException e) {
      Debug.log(3, "IDE: icon not read: %s", e.getMessage());
      return null;
    }
  }

  /** Closes the start-up window, after the -w delay if one was given; harmless when already closed. */
  public static void stopSplash() {
    if (waitStart > 0) {
      try {
        Thread.sleep(waitStart * 1000);
      } catch (InterruptedException e) {
      }
    }

    if (ideSplash != null) {
      Commons.observeStartLog(null);
      ideSplash.close();
      ideSplash = null;
    }
  }

  /**
   * On macOS, ends OculiX before anything runs when Screen Recording or Accessibility is
   * not granted: a capture would only show the desktop picture and the robot would act
   * on nothing. macOS is asked for each missing permission first, so it shows its own
   * prompt. With a window, a notice without buttons says what to turn on and stays five
   * seconds; the message and the commands that open the lists also go to the console,
   * which is all there is without a window ({@code -r}). OculiX ends in every case:
   * macOS applies a permission only to a program that starts after it is given.
   */
  private static void stopWhenMacPermissionsMissing(boolean withWindow) {
    List<MacPermissions.Permission> missing = MacPermissions.missing();
    if (missing.isEmpty()) {
      return;
    }
    MacPermissions.request(missing);
    if (!withWindow) {
      Commons.terminate(1, "%s", MacPermissions.message(missing));
    }
    String lines = missing.stream()
        .map(p -> "- " + _I(p == MacPermissions.Permission.SCREEN_RECORDING
            ? "msgMacPermissionScreen" : "msgMacPermissionAccessibility"))
        .collect(Collectors.joining("\n"));
    try {
      SwingUtilities.invokeAndWait(() -> {
        JOptionPane pane = new JOptionPane(_I("msgMacPermission", lines),
            JOptionPane.WARNING_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[0]);
        JDialog dialog = pane.createDialog(_I("dlgMacPermission"));
        dialog.setModal(false);
        dialog.setVisible(true);
      });
      Thread.sleep(5000);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (InvocationTargetException e) {
      Debug.log(3, "MacPermissions: notice not shown: %s", e.getCause());
    }
    Commons.terminate(1, "%s", MacPermissions.message(missing));
  }

  private static File ideIsRunningFile = null;
  private static FileOutputStream ideIsRunningStrean;

  public static void setIsRunning(File tokenFile, FileOutputStream tokenStream) {
    ideIsRunningFile = tokenFile;
    ideIsRunningStrean = tokenStream;
  }

  public static String[] scriptsPreloadParsedValues = null;
  public static String[] scriptsPreloaded = null;
  public static boolean shouldExecuteOnStart = false;
  public static File scriptToStart = null;
  static String[] sikuliArgs = null;

  private static String[] startArgs = null;
  private static CommandLine cmdLine = null;
  private static CommandArgs cmdArgs = null;
  private static String[] userArgs = new String[0];

  public static void setStartArgs(String[] args) {
    startArgs = args;
    cmdArgs = new CommandArgs();
    cmdLine = cmdArgs.getCommandLine(args);
    userArgs = cmdArgs.getUserArgs();
  }

  public static String[] getUserArgs() {
    return userArgs;
  }

  public static void setUserArgs(String[] args) {
    userArgs = args;
  }

  public static void printHelp() {
    cmdArgs.printHelp();
  }

  public static boolean hasArg(String arg) {
    return cmdLine != null && cmdLine.hasOption(arg);
  }

  public static String getArg(String arg) {
    return cmdLine.getOptionValue(arg);
  }

  public static String[] getArgs(String arg) {
    String[] args = cmdLine.getOptionValues(arg);
    return args;
  }

  public static boolean ideWithConsole = true;

  public static void main(String[] args) {

    for (String arg : args) {
      if ("--gecko".equals(arg)) {
        CommandArgs.skippedArgs.add(arg);
        haveYouGeckoedToday();
      }
      if ("--geeko".equals(arg)) {
        CommandArgs.skippedArgs.add(arg);
        greetTheOtherLizard();
      }
      if ("--claude".equals(arg)) {
        CommandArgs.skippedArgs.add(arg);
        greetTheDevBuddy();
      }
      if ("-q".equals(arg)) {
        Debug.quietOn();
      }
    }

    //region startup
    Commons.setStartClass(Sikulix.class);
    setStartArgs(args);
    sikuliArgs = cmdArgs.getArgs();

    if (hasArg(HELP.shortname())) {
      printHelp();
      System.exit(0);
    }

    // -q is acknowledged in preflight at start of main()

    if (hasArg(VERBOSE.shortname())) {
      if (!Debug.isBeQuiet()) {
        Debug.globalDebugOn();
      }
    }

    if (hasArg(DEBUG.shortname())) {
      String dLevel = getArg(DEBUG.shortname());
      if (!Debug.isBeQuiet()) {
        Debug.setDebugLevel(Commons.getStringAsInteger(dLevel, 3));
      }
    }

    Commons.startLog(1, "final runtime CLI args: [%s]", Arrays.stream(sikuliArgs).filter(Objects::nonNull).collect(Collectors.joining(" ")) );

    if (hasArg(APPDATA.shortname())) {
      String argValue = getArg(APPDATA.shortname());
      if (argValue != null) {
        File path = Commons.setAppDataPath(argValue);
        Commons.setTempFolder(new File(path, "Temp"));
      } else {
        Commons.setTempFolder();
      }
    } else {
      Commons.setTempFolder();
    }

    if (hasArg(LOGFILE.shortname())) {
      Debug.setLogFile(getArg(LOGFILE.shortname()));
    }

    if (hasArg(USERLOGFILE.shortname())) {
      Debug.setUserLogFile(getArg(USERLOGFILE.shortname()));
    }

    String ideConsole = System.getProperty("sikuli.console", "true"); // default: messages go to the IDE console pane
    if (ideConsole.toLowerCase().startsWith("t")) {
      ideWithConsole = true;
    } else {
      if (ideConsole.toLowerCase().startsWith("f")) {
        ideWithConsole = false;
      }
    }

    if (hasArg(CONSOLE.shortname())) {
      ideWithConsole = false;
    }

    if (hasArg(LOAD.shortname())) {
      if (hasArg(RUN.shortname())) {
        Commons.terminate(99, "CLI arg error: -r and -l are mutually exclusive --- terminating");
      }
      scriptsPreloadParsedValues = getArgs(LOAD.shortname());
      scriptsPreloaded = Runner.resolveRelativeFiles(scriptsPreloadParsedValues);
    }

    if (hasArg(EXECUTE.shortname())) {
      if (!hasArg(LOAD.shortname())) {
        Commons.terminate(99, "CLI arg error: -e needs at least one -l --- terminating");
      }
      shouldExecuteOnStart = true;
    }

    if (hasArg(RUN.shortname())) {
      stopWhenMacPermissionsMissing(false);
      Commons.loadOpenCV();
      HotkeyManager.getInstance().addHotkey("Abort", new HotkeyListener() {
        @Override
        public void hotkeyPressed(HotkeyEvent e) {
          if (Sikulix.hasArg("r")) {
            Runner.abortAll();
            Commons.terminate(254, "AbortKey was pressed: aborting all running scripts");
          }
        }
      });
      String[] scripts = Runner.resolveRelativeFiles(getArgs(RUN.shortname()));
      int exitCode = Runner.runScripts(scripts, getUserArgs(), new IRunner.Options());
      if (exitCode > 255) {
        exitCode = 254;
      }
      Commons.terminate(exitCode, "");
    }

    Commons.startLog(1, "IDE starting (%4.1f)", Commons.getSinceStart());
    //endregion

    // FlatLaf must be initialized before any Swing component creation.
    // Order matters: first register the bundled OculiX fonts (Inter / JetBrains
    // Mono / Fraunces) so FlatLaf can resolve them via the .properties theme,
    // then set preferred font families (used as fallback when our brand
    // families are not yet referenced explicitly), then install the LaF
    // (OculixDarkLaf / OculixLightLaf — FlatDarkLaf / FlatLightLaf subclasses
    // that layer the OculiX brand tokens on top).
    OculixFonts.setup();
    // Brand families (Inter, JetBrains Mono) are Latin-only; for the other
    // scripts OculixFonts picks an installed family that draws the language.
    FlatLaf.setPreferredFontFamily(OculixFonts.uiFamily());
    FlatLaf.setPreferredMonospacedFontFamily(OculixFonts.monoFamily());
    String ideTheme = PreferencesUser.get().getIdeTheme();
    if (PreferencesUser.THEME_LIGHT.equals(ideTheme)) {
      OculixLightLaf.setup();
    } else {
      OculixDarkLaf.setup();
    }
    Commons.startLog(1, "fonts + theme (%4.1f)", Commons.getSinceStart());

    stopWhenMacPermissionsMissing(true);

    // Read before the splash starts: read while the splash was starting, the
    // icon kept the main thread waiting for seconds.
    ideIcon = readIdeIcon();

    ideSplash = new OculixSplash();
    Commons.observeStartLog(ideSplash::status);
    ideSplash.show();
    Commons.startLog(1, "splash shown (%4.1f)", Commons.getSinceStart());

    if (Debug.isGlobalDebug()) {
      Commons.show();
    }

    // Belt-and-suspenders: make sure the splash is dismissed on any JVM exit
    // (crash mid-startup, Ctrl+C, uncaught exception, etc.). Without this an
    // abrupt termination can leave the splash window on top indefinitely.
    Runtime.getRuntime().addShutdownHook(new Thread(Sikulix::stopSplash, "oculix-splash-closer"));

    Runtime.getRuntime().addShutdownHook(new Thread() {
      @Override
      public void run() {
        if (ideIsRunningFile != null) {
          try {
            ideIsRunningStrean.close();
          } catch (IOException ex) {
          }
          ideIsRunningFile.delete();
        }
      }
    });

    File ideLockFile = new File(Commons.getTempFolder(), "s_i_k_u_l_i-ide-isrunning");
    boolean shouldTerminate = false;
    String terminateMsg = null;

    try {
      boolean possibleSecondIDE = ! ideLockFile.createNewFile();
      FileOutputStream fileOutputStream = new FileOutputStream(ideLockFile);
      if (null == fileOutputStream.getChannel().tryLock()) {
        terminateMsg = "Terminating: another IDE instance is already running";
        shouldTerminate = true;
      } else {
        if (possibleSecondIDE) {Commons.debug("IDE startup: Reusing an existing IDE lockfile");}
        setIsRunning(ideLockFile, fileOutputStream);
      }
    } catch (Exception ex) {
      terminateMsg = "Terminating on FatalError: cannot access IDE lock\n"
          + ideLockFile + "\n" + ex.getMessage();
      shouldTerminate = true;
    }
    if (shouldTerminate) {
      // Dismiss the splash BEFORE showing the popup - otherwise the top-most
      // splash hides the error dialog and the user only sees a stuck splash.
      stopSplash();
      SX.popError(terminateMsg);
      System.exit(1);
    }

    for (String aFile : Commons.getTempFolder().list()) {
      if ((aFile.startsWith("Sikulix"))
          || (aFile.startsWith("jffi") && aFile.endsWith(".tmp"))) {
        FileManager.deleteFileOrFolder(new File(Commons.getTempFolder(), aFile));
      }
    }

    //region IDE temp folder
    File ideTemp = new File(Commons.getTempFolder(), String.format("Sikulix_%d", FileManager.getRandomInt()));
    ideTemp.mkdirs();
    try {
      File tempTest = new File(ideTemp, "tempTest.txt");
      FileManager.writeStringToFile("temp test", tempTest);
      boolean success = true;
      if (tempTest.exists()) {
        tempTest.delete();
        if (tempTest.exists()) {
          success = false;
        }
      } else {
        success = false;
      }
      if (!success) {
        throw new SikuliXception(String.format("init: temp folder not useable: %s", Commons.getTempFolder()));
      }
    } catch (Exception e) {
      throw new SikuliXception(String.format("init: temp folder not useable: %s", Commons.getTempFolder()));
    }
    Commons.setIDETemp(ideTemp);
    //endregion

    // apple.laf.useScreenMenuBar removed — FlatLaf handles macOS menu integration natively

    Commons.startLog(1, "lock + temp cleanup (%4.1f)", Commons.getSinceStart());
    SikulixIDE.start();
    //endregion
  }

  // Counts --gecko sightings. The JVM exits two lines later, so the count
  // never survives, is never read, and serves no purpose whatsoever.
  // It knows what it did. That's enough.
  private static int geckoSightings = 0;

  // The apt-get moo of visual automation. (Debian's super-cow has mooed
  // since 1999 without ever damaging apt's credibility. We checked.)
  private static void haveYouGeckoedToday() {
    geckoSightings++;
    printAsciiResource("/gecko-ascii.txt");
    System.out.println("  If you can see it, you can automate it.");
    System.out.println("  (The gecko has one eye. It has never needed two.)");
    System.exit(0);
  }

  // --geeko: homage to the other lizard. SUSE's mascot has been a gecko
  // since 1994 — sixteen years before ours opened its eye. Respect is due.
  private static void greetTheOtherLizard() {
    printAsciiResource("/geeko-ascii.txt");
    System.out.println("  Greetings from one lizard to another.");
    System.out.println("  (Tested on openSUSE Leap 15.6. The chameleon was a gracious host.)");
    System.out.println();
    System.out.println("  Geeko is the beloved mascot of SUSE. SUSE and the SUSE logo are");
    System.out.println("  trademarks of SUSE LLC. This is a community homage, not an affiliation.");
    System.exit(0);
  }

  // --claude: a wink to the dev buddy. Check the git log of this repo —
  // half the lines in here were written four-handed. This is the other
  // half of the handshake.
  private static void greetTheDevBuddy() {
    printAsciiResource("/claude-ascii.txt");
    System.out.println("  Pair programming since March 2026.");
    System.out.println("  (Half the commits say Co-authored-by. Now the product says it too.)");
    System.out.println();
    System.out.println("  Claude is built by Anthropic. Claude and the Claude wordmark are");
    System.out.println("  trademarks of Anthropic, PBC. This is a thank-you, not an affiliation.");
    System.exit(0);
  }

  private static void printAsciiResource(String name) {
    try (java.io.InputStream is = Sikulix.class.getResourceAsStream(name)) {
      if (is != null) {
        System.out.println(new String(is.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
      }
    } catch (java.io.IOException ignored) {
      // A lizard that cannot be seen cannot be automated. We move on.
    }
  }
}
