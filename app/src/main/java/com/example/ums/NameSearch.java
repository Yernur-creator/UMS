package com.example.ums;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NameSearch {
    private NameSearch() { }
    public static <T extends NamedRecord> List<T> find(List<T> source, String query, boolean ascending) {
        String needle = query.trim().toLowerCase(Locale.ROOT);
        List<T> found = new ArrayList<>();
        for (T p : source) {
            String first = p.getFirstName().toLowerCase(Locale.ROOT);
            String last = p.getLastName().toLowerCase(Locale.ROOT);
            if ((first + " " + last).contains(needle) || (last + " " + first).contains(needle)) found.add(p);
        }
        Collator collator = Collator.getInstance(new Locale("kk", "KZ"));
        collator.setStrength(Collator.PRIMARY);
        found.sort((a,b) -> {
            int c = collator.compare(a.getLastName(), b.getLastName());
            if (c == 0) c = collator.compare(a.getFirstName(), b.getFirstName());
            return ascending ? c : -c;
        });
        return found;
    }
}
