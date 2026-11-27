package org.swrlapi;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Exercises GHSA-xxph-c9ww-hj94 against the Guava actually resolved by the core reactor. */
public class GuavaSecurityIT
{
  @Test public void compactSetRejectsInflatedSize() throws Exception
  {
    checkInLimitedHeap("CompactHashSet");
  }

  @Test public void compactLinkedSetRejectsInflatedSize() throws Exception
  {
    checkInLimitedHeap("CompactLinkedHashSet");
  }

  @Test public void compactMapRejectsInflatedSize() throws Exception
  {
    checkInLimitedHeap("CompactHashMap");
  }

  @Test public void compactLinkedMapRejectsInflatedSize() throws Exception
  {
    checkInLimitedHeap("CompactLinkedHashMap");
  }

  private void checkInLimitedHeap(String type) throws Exception
  {
    Path log = Files.createTempFile("swrlapi-guava-security-", ".log");
    Process process = null;
    try {
      // A regressed dependency must fail this child, not exhaust the integration-test JVM.
      process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-Xmx64m", "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
        GuavaSecurityIT.class.getName(), type).redirectErrorStream(true).redirectOutput(log.toFile()).start();
      assertTrue("Deserialization did not terminate for " + type, process.waitFor(20, TimeUnit.SECONDS));
      assertEquals(Files.readString(log), 0, process.exitValue());
      assertTrue(Files.readString(log).contains("Rejected inflated size: " + type));
    } finally {
      if (process != null && process.isAlive()) {
        process.destroyForcibly();
        process.waitFor(5, TimeUnit.SECONDS);
      }
      Files.deleteIfExists(log);
    }
  }

  @SuppressWarnings("unchecked")
  public static void main(String[] args) throws Exception
  {
    Class<?> type = Class.forName("com.google.common.collect." + args[0]);
    Method create = type.getDeclaredMethod("create");
    create.setAccessible(true);
    Object collection = create.invoke(null);
    if (collection instanceof Set)
      ((Set<String>)collection).add("entry");
    else
      ((Map<String, String>)collection).put("key", "value");

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
      output.writeObject(collection);
    }
    byte[] serialized = bytes.toByteArray();
    try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(serialized))) {
      if (!collection.equals(input.readObject()))
        throw new AssertionError("Valid collection failed to round trip");
    }

    // The serial form stores the element count as a four-byte block. Keep the one
    // real entry, but claim roughly a billion entries in that block.
    int countOffset = -1;
    for (int i = 0; i + 5 < serialized.length; i++) {
      if (serialized[i] == 0x77 && serialized[i + 1] == 4 && serialized[i + 2] == 0
        && serialized[i + 3] == 0 && serialized[i + 4] == 0 && serialized[i + 5] == 1) {
        if (countOffset != -1)
          throw new AssertionError("Ambiguous size field in fixture");
        countOffset = i + 2;
      }
    }
    if (countOffset == -1)
      throw new AssertionError("Missing size field in fixture");
    serialized[countOffset] = 0x3f;
    serialized[countOffset + 1] = (byte)0xff;
    serialized[countOffset + 2] = (byte)0xff;
    serialized[countOffset + 3] = (byte)0xff;

    try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(serialized))) {
      input.readObject();
      throw new AssertionError("Accepted an impossible element count");
    } catch (IOException expected) {
      // Truncated input must fail normally, without an eager allocation or OOME.
      System.out.println("Rejected inflated size: " + args[0]);
    }
  }
}
