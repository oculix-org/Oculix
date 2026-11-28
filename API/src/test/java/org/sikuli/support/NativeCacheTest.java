/*
 * Copyright (c) 2010-2026, sikuli.org, sikulix.com, oculix-org - MIT license
 */
package org.sikuli.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The native cache writes a copy of a resource once, and again only when the
 * copy on disk is not the resource any more.
 */
class NativeCacheTest {

  /** Long ago: a file that still carries this date has not been written again. */
  private static final FileTime LONG_AGO = FileTime.fromMillis(978_307_200_000L);

  /** A resource that sits inside a jar on the test classpath, as the natives do. */
  private static URL resourceInAJar() {
    URL resource = NativeCacheTest.class.getClassLoader().getResource("org/opencv/core/Core.class");
    assertNotNull(resource, "the Apertix jar is on the classpath");
    assertEquals("jar", resource.getProtocol(), "the resource comes from a jar");
    return resource;
  }

  private static byte[] bytesOf(URL resource) throws IOException {
    try (InputStream in = resource.openStream()) {
      return in.readAllBytes();
    }
  }

  @Test
  void theFirstCallWritesAnExactCopy(@TempDir Path dir) throws IOException {
    URL resource = resourceInAJar();

    Path copy = Commons.cachedNative(resource, dir.resolve("4.14.0-0").resolve("tier"), "native.bin");

    assertTrue(Files.isRegularFile(copy));
    assertArrayEquals(bytesOf(resource), Files.readAllBytes(copy));
  }

  @Test
  void aCopyThatMatchesIsNotWrittenAgain(@TempDir Path dir) throws IOException {
    URL resource = resourceInAJar();
    Path copy = Commons.cachedNative(resource, dir, "native.bin");
    Files.setLastModifiedTime(copy, LONG_AGO);

    Path again = Commons.cachedNative(resource, dir, "native.bin");

    assertEquals(copy, again);
    assertEquals(LONG_AGO, Files.getLastModifiedTime(again));
  }

  @Test
  void aCopyOfTheSameSizeButOtherContentIsReplaced(@TempDir Path dir) throws IOException {
    URL resource = resourceInAJar();
    Path copy = Commons.cachedNative(resource, dir, "native.bin");
    byte[] damaged = Files.readAllBytes(copy);
    damaged[damaged.length / 2] ^= 0x55;
    Files.write(copy, damaged);

    Commons.cachedNative(resource, dir, "native.bin");

    assertArrayEquals(bytesOf(resource), Files.readAllBytes(copy));
  }

  @Test
  void aTruncatedCopyIsReplaced(@TempDir Path dir) throws IOException {
    URL resource = resourceInAJar();
    Path copy = Commons.cachedNative(resource, dir, "native.bin");
    Files.write(copy, new byte[]{1, 2, 3});

    Commons.cachedNative(resource, dir, "native.bin");

    assertArrayEquals(bytesOf(resource), Files.readAllBytes(copy));
  }

  @Test
  void aResourceOutsideAJarIsCachedTheSameWay(@TempDir Path dir) throws IOException {
    Path source = dir.resolve("source.bin");
    Files.write(source, new byte[]{10, 20, 30, 40, 50});
    URL resource = source.toUri().toURL();
    Path cache = dir.resolve("cache");

    Path copy = Commons.cachedNative(resource, cache, "native.bin");
    Files.setLastModifiedTime(copy, LONG_AGO);
    Commons.cachedNative(resource, cache, "native.bin");

    assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(copy));
    assertEquals(LONG_AGO, Files.getLastModifiedTime(copy));
  }

  @Test
  void noPartialFileIsLeftBehind(@TempDir Path dir) throws IOException {
    URL resource = resourceInAJar();
    Commons.cachedNative(resource, dir, "native.bin");
    Commons.cachedNative(resource, dir, "native.bin");

    try (Stream<Path> files = Files.list(dir)) {
      assertEquals(1, files.count(), "only the copy itself is in the folder");
    }
  }
}
