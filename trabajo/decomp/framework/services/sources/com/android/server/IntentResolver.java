package com.android.server;

import android.content.Intent;
import android.content.IntentFilter;
import android.util.Log;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* loaded from: classes.dex */
public class IntentResolver<F extends IntentFilter, R> {
    private static final boolean DEBUG = false;
    private static final String TAG = "IntentResolver";
    private static final boolean localLOGV = false;
    private static final Comparator mResolvePrioritySorter = new Comparator() { // from class: com.android.server.IntentResolver.1
        @Override // java.util.Comparator
        public int compare(Object o1, Object o2) {
            float q1 = ((IntentFilter) o1).getPriority();
            float q2 = ((IntentFilter) o2).getPriority();
            if (q1 > q2) {
                return -1;
            }
            return q1 < q2 ? 1 : 0;
        }
    };
    private final HashSet<F> mFilters = new HashSet<>();
    private final HashMap<String, ArrayList<F>> mTypeToFilter = new HashMap<>();
    private final HashMap<String, ArrayList<F>> mBaseTypeToFilter = new HashMap<>();
    private final HashMap<String, ArrayList<F>> mWildTypeToFilter = new HashMap<>();
    private final HashMap<String, ArrayList<F>> mSchemeToFilter = new HashMap<>();
    private final HashMap<String, ArrayList<F>> mActionToFilter = new HashMap<>();
    private final HashMap<String, ArrayList<F>> mTypedActionToFilter = new HashMap<>();

    public void addFilter(F f) {
        this.mFilters.add(f);
        int numS = register_intent_filter(f, f.schemesIterator(), this.mSchemeToFilter, "      Scheme: ");
        int numT = register_mime_types(f, "      Type: ");
        if (numS == 0 && numT == 0) {
            register_intent_filter(f, f.actionsIterator(), this.mActionToFilter, "      Action: ");
        }
        if (numT != 0) {
            register_intent_filter(f, f.actionsIterator(), this.mTypedActionToFilter, "      TypedAction: ");
        }
    }

    public void removeFilter(F f) {
        removeFilterInternal(f);
        this.mFilters.remove(f);
    }

    void removeFilterInternal(F f) {
        int numS = unregister_intent_filter(f, f.schemesIterator(), this.mSchemeToFilter, "      Scheme: ");
        int numT = unregister_mime_types(f, "      Type: ");
        if (numS == 0 && numT == 0) {
            unregister_intent_filter(f, f.actionsIterator(), this.mActionToFilter, "      Action: ");
        }
        if (numT != 0) {
            unregister_intent_filter(f, f.actionsIterator(), this.mTypedActionToFilter, "      TypedAction: ");
        }
    }

    void dumpMap(PrintWriter out, String prefix, Map<String, ArrayList<F>> map) {
        String eprefix = prefix + "  ";
        String fprefix = prefix + "    ";
        for (Map.Entry<String, ArrayList<F>> e : map.entrySet()) {
            out.print(eprefix);
            out.print(e.getKey());
            out.println(":");
            ArrayList<F> a = e.getValue();
            int N = a.size();
            for (int i = 0; i < N; i++) {
                dumpFilter(out, fprefix, a.get(i));
            }
        }
    }

    public void dump(PrintWriter out, String prefix) {
        String innerPrefix = prefix + "  ";
        out.print(prefix);
        out.println("Full MIME Types:");
        dumpMap(out, innerPrefix, this.mTypeToFilter);
        out.println(" ");
        out.print(prefix);
        out.println("Base MIME Types:");
        dumpMap(out, innerPrefix, this.mBaseTypeToFilter);
        out.println(" ");
        out.print(prefix);
        out.println("Wild MIME Types:");
        dumpMap(out, innerPrefix, this.mWildTypeToFilter);
        out.println(" ");
        out.print(prefix);
        out.println("Schemes:");
        dumpMap(out, innerPrefix, this.mSchemeToFilter);
        out.println(" ");
        out.print(prefix);
        out.println("Non-Data Actions:");
        dumpMap(out, innerPrefix, this.mActionToFilter);
        out.println(" ");
        out.print(prefix);
        out.println("MIME Typed Actions:");
        dumpMap(out, innerPrefix, this.mTypedActionToFilter);
    }

    private class IteratorWrapper implements Iterator<F> {
        private F mCur;
        private final Iterator<F> mI;

        IteratorWrapper(Iterator<F> it) {
            this.mI = it;
        }

        @Override // java.util.Iterator
        public boolean hasNext() {
            return this.mI.hasNext();
        }

        @Override // java.util.Iterator
        public F next() {
            F next = this.mI.next();
            this.mCur = next;
            return next;
        }

        @Override // java.util.Iterator
        public void remove() {
            if (this.mCur != null) {
                IntentResolver.this.removeFilterInternal(this.mCur);
            }
            this.mI.remove();
        }
    }

    public Iterator<F> filterIterator() {
        return new IteratorWrapper(this.mFilters.iterator());
    }

    public Set<F> filterSet() {
        return Collections.unmodifiableSet(this.mFilters);
    }

    public List<R> queryIntentFromList(Intent intent, String resolvedType, boolean defaultOnly, ArrayList<ArrayList<F>> listCut) {
        ArrayList<R> resultList = new ArrayList<>();
        boolean debug = (intent.getFlags() & 8) != 0;
        String scheme = intent.getScheme();
        int N = listCut.size();
        for (int i = 0; i < N; i++) {
            buildResolveList(intent, debug, defaultOnly, resolvedType, scheme, listCut.get(i), resultList);
        }
        sortResults(resultList);
        return resultList;
    }

    public List<R> queryIntent(Intent intent, String resolvedType, boolean defaultOnly) {
        int slashpos;
        String scheme = intent.getScheme();
        ArrayList<R> finalList = new ArrayList<>();
        boolean debug = (intent.getFlags() & 8) != 0;
        if (debug) {
            Log.v(TAG, "Resolving type " + resolvedType + " scheme " + scheme + " of intent " + intent);
        }
        ArrayList<F> firstTypeCut = null;
        ArrayList<F> secondTypeCut = null;
        ArrayList<F> thirdTypeCut = null;
        ArrayList<F> schemeCut = null;
        if (resolvedType != null && (slashpos = resolvedType.indexOf(47)) > 0) {
            String baseType = resolvedType.substring(0, slashpos);
            if (!baseType.equals("*")) {
                if (resolvedType.length() != slashpos + 2 || resolvedType.charAt(slashpos + 1) != '*') {
                    firstTypeCut = this.mTypeToFilter.get(resolvedType);
                    if (debug) {
                        Log.v(TAG, "First type cut: " + firstTypeCut);
                    }
                    secondTypeCut = this.mWildTypeToFilter.get(baseType);
                    if (debug) {
                        Log.v(TAG, "Second type cut: " + secondTypeCut);
                    }
                } else {
                    firstTypeCut = this.mBaseTypeToFilter.get(baseType);
                    if (debug) {
                        Log.v(TAG, "First type cut: " + firstTypeCut);
                    }
                    secondTypeCut = this.mWildTypeToFilter.get(baseType);
                    if (debug) {
                        Log.v(TAG, "Second type cut: " + secondTypeCut);
                    }
                }
                thirdTypeCut = this.mWildTypeToFilter.get("*");
                if (debug) {
                    Log.v(TAG, "Third type cut: " + thirdTypeCut);
                }
            } else if (intent.getAction() != null) {
                firstTypeCut = this.mTypedActionToFilter.get(intent.getAction());
                if (debug) {
                    Log.v(TAG, "Typed Action list: " + firstTypeCut);
                }
            }
        }
        if (scheme != null) {
            ArrayList<F> schemeCut2 = this.mSchemeToFilter.get(scheme);
            schemeCut = schemeCut2;
            if (debug) {
                Log.v(TAG, "Scheme list: " + schemeCut);
            }
        }
        if (resolvedType == null && scheme == null && intent.getAction() != null) {
            firstTypeCut = this.mActionToFilter.get(intent.getAction());
            if (debug) {
                Log.v(TAG, "Action list: " + firstTypeCut);
            }
        }
        if (firstTypeCut != null) {
            buildResolveList(intent, debug, defaultOnly, resolvedType, scheme, firstTypeCut, finalList);
        }
        if (secondTypeCut != null) {
            buildResolveList(intent, debug, defaultOnly, resolvedType, scheme, secondTypeCut, finalList);
        }
        if (thirdTypeCut != null) {
            buildResolveList(intent, debug, defaultOnly, resolvedType, scheme, thirdTypeCut, finalList);
        }
        if (schemeCut != null) {
            buildResolveList(intent, debug, defaultOnly, resolvedType, scheme, schemeCut, finalList);
        }
        sortResults(finalList);
        if (debug) {
            Log.v(TAG, "Final result list:");
            Iterator i$ = finalList.iterator();
            while (i$.hasNext()) {
                R r = i$.next();
                Log.v(TAG, "  " + r);
            }
        }
        return finalList;
    }

    protected boolean allowFilterResult(F filter, List<R> dest) {
        return true;
    }

    /* JADX WARN: Multi-variable type inference failed */
    protected R newResult(F f, int match) {
        return f;
    }

    protected void sortResults(List<R> results) {
        Collections.sort(results, mResolvePrioritySorter);
    }

    protected void dumpFilter(PrintWriter out, String prefix, F filter) {
        out.print(prefix);
        out.println(filter);
    }

    private final int register_mime_types(F filter, String prefix) {
        Iterator<String> i = filter.typesIterator();
        if (i == null) {
            return 0;
        }
        int num = 0;
        while (i.hasNext()) {
            String name = i.next();
            num++;
            String baseName = name;
            int slashpos = name.indexOf(47);
            if (slashpos > 0) {
                baseName = name.substring(0, slashpos).intern();
            } else {
                name = name + "/*";
            }
            ArrayList<F> array = this.mTypeToFilter.get(name);
            if (array == null) {
                array = new ArrayList<>();
                this.mTypeToFilter.put(name, array);
            }
            array.add(filter);
            if (slashpos > 0) {
                ArrayList<F> array2 = this.mBaseTypeToFilter.get(baseName);
                if (array2 == null) {
                    array2 = new ArrayList<>();
                    this.mBaseTypeToFilter.put(baseName, array2);
                }
                array2.add(filter);
            } else {
                ArrayList<F> array3 = this.mWildTypeToFilter.get(baseName);
                if (array3 == null) {
                    array3 = new ArrayList<>();
                    this.mWildTypeToFilter.put(baseName, array3);
                }
                array3.add(filter);
            }
        }
        return num;
    }

    private final int unregister_mime_types(F filter, String prefix) {
        Iterator<String> i = filter.typesIterator();
        if (i == null) {
            return 0;
        }
        int num = 0;
        while (i.hasNext()) {
            String name = i.next();
            num++;
            String baseName = name;
            int slashpos = name.indexOf(47);
            if (slashpos > 0) {
                baseName = name.substring(0, slashpos).intern();
            } else {
                name = name + "/*";
            }
            if (!remove_all_objects(this.mTypeToFilter.get(name), filter)) {
                this.mTypeToFilter.remove(name);
            }
            if (slashpos > 0) {
                if (!remove_all_objects(this.mBaseTypeToFilter.get(baseName), filter)) {
                    this.mBaseTypeToFilter.remove(baseName);
                }
            } else if (!remove_all_objects(this.mWildTypeToFilter.get(baseName), filter)) {
                this.mWildTypeToFilter.remove(baseName);
            }
        }
        return num;
    }

    private final int register_intent_filter(F filter, Iterator<String> i, HashMap<String, ArrayList<F>> dest, String prefix) {
        if (i == null) {
            return 0;
        }
        int num = 0;
        while (i.hasNext()) {
            String name = i.next();
            num++;
            ArrayList<F> array = dest.get(name);
            if (array == null) {
                array = new ArrayList<>();
                dest.put(name, array);
            }
            array.add(filter);
        }
        return num;
    }

    private final int unregister_intent_filter(F filter, Iterator<String> i, HashMap<String, ArrayList<F>> dest, String prefix) {
        if (i == null) {
            return 0;
        }
        int num = 0;
        while (i.hasNext()) {
            String name = i.next();
            num++;
            if (!remove_all_objects(dest.get(name), filter)) {
                dest.remove(name);
            }
        }
        return num;
    }

    private final boolean remove_all_objects(List<F> list, Object object) {
        if (list == null) {
            return DEBUG;
        }
        int N = list.size();
        int idx = 0;
        while (idx < N) {
            if (list.get(idx) == object) {
                list.remove(idx);
                idx--;
                N--;
            }
            idx++;
        }
        if (N > 0) {
            return true;
        }
        return DEBUG;
    }

    private void buildResolveList(Intent intent, boolean debug, boolean defaultOnly, String resolvedType, String scheme, List<F> src, List<R> dest) {
        String reason;
        Set<String> categories = intent.getCategories();
        int N = src != null ? src.size() : 0;
        boolean hasNonDefaults = DEBUG;
        for (int i = 0; i < N; i++) {
            F filter = src.get(i);
            if (debug) {
                Log.v(TAG, "Matching against filter " + filter);
            }
            if (!allowFilterResult(filter, dest)) {
                if (debug) {
                    Log.v(TAG, "  Filter's target already added");
                }
            } else {
                int match = filter.match(intent.getAction(), resolvedType, scheme, intent.getData(), categories, TAG);
                if (match >= 0) {
                    if (debug) {
                        Log.v(TAG, "  Filter matched!  match=0x" + Integer.toHexString(match));
                    }
                    if (!defaultOnly || filter.hasCategory("android.intent.category.DEFAULT")) {
                        R oneResult = newResult(filter, match);
                        if (oneResult != null) {
                            dest.add(oneResult);
                        }
                    } else {
                        hasNonDefaults = true;
                    }
                } else if (debug) {
                    switch (match) {
                        case -4:
                            reason = "category";
                            break;
                        case -3:
                            reason = "action";
                            break;
                        case -2:
                            reason = "data";
                            break;
                        case KeyInputQueue.FILTER_ABORT /* -1 */:
                            reason = "type";
                            break;
                        default:
                            reason = "unknown reason";
                            break;
                    }
                    Log.v(TAG, "  Filter did not match: " + reason);
                }
            }
        }
        if (dest.size() == 0 && hasNonDefaults) {
            Log.w(TAG, "resolveIntent failed: found match, but none with Intent.CATEGORY_DEFAULT");
        }
    }
}
