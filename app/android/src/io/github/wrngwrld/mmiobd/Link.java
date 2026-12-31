package io.github.wrngwrld.mmiobd;

import java.io.IOException;

/** Something that takes a line for the adapter and gives back what comes before the next ">" */
interface Link {
    String ask(String line, long timeout) throws IOException, InterruptedException;
    final class Gone extends IOException { Gone() { super("gone"); } }
}
