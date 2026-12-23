package com.breno2840.velmora.util;

import java.util.Comparator;

/**
 * Natural filename ordering for manga pages (page2 before page10).
 * Kept in Java as a small interoperability example; parsing and reader logic stay Kotlin-first.
 */
public final class PageNameComparator implements Comparator<String> {
    @Override
    public int compare(String left, String right) {
        int i = 0;
        int j = 0;

        while (i < left.length() && j < right.length()) {
            char a = left.charAt(i);
            char b = right.charAt(j);

            if (Character.isDigit(a) && Character.isDigit(b)) {
                int startI = i;
                int startJ = j;
                while (i < left.length() && left.charAt(i) == '0') i++;
                while (j < right.length() && right.charAt(j) == '0') j++;

                int numberI = i;
                int numberJ = j;
                while (i < left.length() && Character.isDigit(left.charAt(i))) i++;
                while (j < right.length() && Character.isDigit(right.charAt(j))) j++;

                int lengthI = i - numberI;
                int lengthJ = j - numberJ;
                if (lengthI != lengthJ) return Integer.compare(lengthI, lengthJ);

                int numeric = left.regionMatches(numberI, right, numberJ, lengthI)
                        ? 0
                        : left.substring(numberI, i).compareTo(right.substring(numberJ, j));
                if (numeric != 0) return numeric;

                int fullLengthI = i - startI;
                int fullLengthJ = j - startJ;
                if (fullLengthI != fullLengthJ) return Integer.compare(fullLengthI, fullLengthJ);
            } else {
                int folded = Character.compare(Character.toLowerCase(a), Character.toLowerCase(b));
                if (folded != 0) return folded;
                i++;
                j++;
            }
        }

        int remaining = Integer.compare(left.length() - i, right.length() - j);
        return remaining != 0 ? remaining : left.compareToIgnoreCase(right);
    }
}
