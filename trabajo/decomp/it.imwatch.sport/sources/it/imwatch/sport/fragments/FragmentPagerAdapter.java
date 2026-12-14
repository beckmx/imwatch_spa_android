package it.imwatch.sport.fragments;

import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentManager;
import android.support.v4.app.FragmentStatePagerAdapter;
import com.viewpagerindicator.IconPagerAdapter;
import java.util.ArrayList;

/* loaded from: classes.dex */
public class FragmentPagerAdapter extends FragmentStatePagerAdapter implements IconPagerAdapter {
    private ArrayList<Fragment> frags;

    public FragmentPagerAdapter(FragmentManager fm, ArrayList<Fragment> fragments, int icon_res_id) {
        super(fm);
        if (fragments != null) {
            this.frags = fragments;
        } else {
            this.frags = new ArrayList<>();
        }
    }

    @Override // android.support.v4.app.FragmentStatePagerAdapter
    public Fragment getItem(int position) {
        return this.frags.get(position);
    }

    @Override // android.support.v4.view.PagerAdapter, com.viewpagerindicator.IconPagerAdapter
    public int getCount() {
        return this.frags.size();
    }

    @Override // android.support.v4.view.PagerAdapter
    public CharSequence getPageTitle(int position) {
        return null;
    }

    @Override // com.viewpagerindicator.IconPagerAdapter
    public int getIconResId(int index) {
        return ((GeneralFragment) this.frags.get(index)).getIconResId();
    }
}
