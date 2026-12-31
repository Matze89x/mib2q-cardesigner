package io.github.wrngwrld.mmiobd;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** v1.9, v1.9.1, v1.9-beta20 (before v1.9), and what git says between two of them: v1.9-beta20-3-g1234567 */
final class Version implements Comparable<Version> {
    private static final Pattern FORM = Pattern.compile("(v(\\d+(?:\\.\\d+)*)(?:-beta(\\d+))?)(?:-\\d+-g[0-9a-f]+)?(?:-dirty)?");
    static final Version NONE = new Version("", new int[5]);
    final String name; private final int[] key;
    private Version(String name, int[] key) { this.name = name; this.key = key; }
    boolean beta() { return key[4] != Integer.MAX_VALUE; }
    /** null: not a version */
    static Version of(String s) {
        Matcher m = FORM.matcher(s); if (!m.matches()) return null; int[] k = new int[5]; String[] n = m.group(2).split("\\.");
        try { for (int i = 0; i < 4 && i < n.length; i++) k[i] = Integer.parseInt(n[i]); k[4] = m.group(3) == null ? Integer.MAX_VALUE : Integer.parseInt(m.group(3)); } catch (NumberFormatException e) { return null; } return new Version(m.group(1), k);
    }
    @Override public int compareTo(Version o) { for (int i = 0; i < 5; i++) if (key[i] != o.key[i]) return Integer.compare(key[i], o.key[i]); return 0; }
    @Override public boolean equals(Object o) { return o instanceof Version && compareTo((Version) o) == 0; }
    @Override public int hashCode() { return java.util.Arrays.hashCode(key); }
}
