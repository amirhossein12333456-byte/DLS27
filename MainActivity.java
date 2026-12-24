package com.dls27.gallery;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public class MainActivity extends Activity {
    private final int navy = Color.rgb(16, 26, 45);
    private final int gold = Color.rgb(232, 185, 35);
    private final ArrayList<MediaItem> items = new ArrayList<>();
    private final ArrayList<String> albums = new ArrayList<>();
    private GridView grid;
    private Spinner albumSpinner;
    private GalleryAdapter adapter;
    private String selectedAlbum = "همه آلبوم‌ها";
    private TextView empty;

    static class MediaItem {
        Uri uri; String name; String album; boolean video;
        MediaItem(Uri u, String n, String a, boolean v) { uri=u; name=n; album=a; video=v; }
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(navy);
        getWindow().setNavigationBarColor(navy);
        buildScreen();
        if (hasMediaPermission()) loadMedia(); else requestMediaPermission();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(245,247,251));
        LinearLayout header = new LinearLayout(this); header.setOrientation(LinearLayout.VERTICAL); header.setPadding(dp(18),dp(16),dp(18),dp(14)); header.setBackgroundColor(navy);
        TextView title = new TextView(this); title.setText("DLS27"); title.setTextColor(Color.WHITE); title.setTextSize(25); title.setTypeface(Typeface.DEFAULT,Typeface.BOLD); title.setGravity(Gravity.CENTER);
        TextView subtitle = new TextView(this); subtitle.setText("گالری عکس‌ها و ویدیوهای شما"); subtitle.setTextColor(0xFFCAD3E2); subtitle.setTextSize(12); subtitle.setGravity(Gravity.CENTER); subtitle.setPadding(0,dp(4),0,dp(8));
        header.addView(title); header.addView(subtitle); root.addView(header);
        albumSpinner = new Spinner(this); albumSpinner.setPadding(dp(12),dp(6),dp(12),dp(6));
        LinearLayout filter = new LinearLayout(this); filter.setPadding(dp(12),dp(6),dp(12),dp(6)); filter.addView(albumSpinner,new LinearLayout.LayoutParams(-1,dp(48))); root.addView(filter);
        grid = new GridView(this); grid.setNumColumns(3); grid.setVerticalSpacing(dp(3)); grid.setHorizontalSpacing(dp(3)); grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH); grid.setPadding(dp(3),dp(3),dp(3),dp(3)); grid.setClipToPadding(false);
        adapter = new GalleryAdapter(); grid.setAdapter(adapter); root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        empty = new TextView(this); empty.setTextColor(0xFF526078); empty.setTextSize(15); empty.setGravity(Gravity.CENTER); empty.setPadding(dp(24),dp(20),dp(24),dp(20)); empty.setText("برای نمایش عکس‌ها، اجازه دسترسی به تصاویر و ویدیوها را بدهید."); root.addView(empty);
        setContentView(root);
        albumSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){ public void onNothingSelected(AdapterView<?> p){} public void onItemSelected(AdapterView<?> p,View v,int pos,long id){ if(pos>=0 && pos<albums.size()){selectedAlbum=albums.get(pos); refreshGrid();}}});
        grid.setOnItemClickListener((p,v,pos,id)->openItem((MediaItem)adapter.getItem(pos)));
        grid.setOnItemLongClickListener((p,v,pos,id)->{ MediaItem m=(MediaItem)adapter.getItem(pos); Toast.makeText(this,m.name,Toast.LENGTH_SHORT).show(); return true; });
    }

    private boolean hasMediaPermission() {
        if (Build.VERSION.SDK_INT >= 34) return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)==PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 33) return checkSelfPermission(Manifest.permission.READ_MEDIA_IMAGES)==PackageManager.PERMISSION_GRANTED;
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    private void requestMediaPermission() {
        if (Build.VERSION.SDK_INT >= 34) requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED},41);
        else if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.READ_MEDIA_IMAGES,Manifest.permission.READ_MEDIA_VIDEO},41);
        else requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},41);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results){ super.onRequestPermissionsResult(requestCode,permissions,results); if(requestCode==41){ if(hasMediaPermission()) loadMedia(); else {empty.setText("دسترسی داده نشد. از تنظیمات برنامه، اجازه عکس‌ها و ویدیوها را فعال کنید."); Toast.makeText(this,"برای نمایش رسانه‌ها به مجوز نیاز است",Toast.LENGTH_LONG).show();}} }

    private void loadMedia() {
        items.clear(); albums.clear(); albums.add("همه آلبوم‌ها");
        Uri collection = (Build.VERSION.SDK_INT >= 29) ? MediaStore.Files.getContentUri("external") : MediaStore.Files.getContentUri("external");
        String[] projection = {MediaStore.Files.FileColumns._ID,MediaStore.Files.FileColumns.DISPLAY_NAME,MediaStore.Images.ImageColumns.BUCKET_DISPLAY_NAME,MediaStore.Files.FileColumns.MEDIA_TYPE};
        String selection = MediaStore.Files.FileColumns.MEDIA_TYPE + "=? OR " + MediaStore.Files.FileColumns.MEDIA_TYPE + "=?";
        String[] args = {String.valueOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE),String.valueOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO)};
        String order = MediaStore.Files.FileColumns.DATE_ADDED + " DESC";
        try(Cursor c=getContentResolver().query(collection,projection,selection,args,order)) {
            if(c!=null) while(c.moveToNext()) {
                long id=c.getLong(0); String name=c.getString(1); String album=c.getString(2); int type=c.getInt(3); boolean video=type==MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO;
                Uri base=video?MediaStore.Video.Media.EXTERNAL_CONTENT_URI:MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                Uri uri=ContentUris.withAppendedId(base,id);
                if(album==null || album.trim().isEmpty()) album="بدون آلبوم";
                items.add(new MediaItem(uri,name==null?"":name,album,video)); if(!albums.contains(album)) albums.add(album);
            }
        } catch(Exception e){ empty.setText("خواندن رسانه‌ها با مشکل روبه‌رو شد: "+e.getMessage()); }
        android.widget.ArrayAdapter<String> a=new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_item,albums); a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); albumSpinner.setAdapter(a);
        refreshGrid();
    }
    private void refreshGrid(){ if(adapter==null)return; adapter.notifyDataSetChanged(); boolean any=false; for(MediaItem m:items) if(selectedAlbum.equals("همه آلبوم‌ها")||selectedAlbum.equals(m.album)){any=true;break;} empty.setVisibility(any?View.GONE:View.VISIBLE); grid.setVisibility(any?View.VISIBLE:View.GONE); if(!any)empty.setText("هنوز عکسی یا ویدیویی در این آلبوم پیدا نشد."); }
    private void openItem(MediaItem item){ try { Intent i=new Intent(Intent.ACTION_VIEW); i.setDataAndType(item.uri,item.video?"video/*":"image/*"); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); startActivity(i); } catch(Exception e){Toast.makeText(this,"برنامه‌ای برای باز کردن این فایل پیدا نشد",Toast.LENGTH_SHORT).show();} }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}

    private class GalleryAdapter extends BaseAdapter {
        public int getCount(){int n=0;for(MediaItem m:items)if(selectedAlbum.equals("همه آلبوم‌ها")||selectedAlbum.equals(m.album))n++;return n;}
        public Object getItem(int position){for(MediaItem m:items)if(selectedAlbum.equals("همه آلبوم‌ها")||selectedAlbum.equals(m.album)){if(position--==0)return m;}return null;}
        public long getItemId(int p){return p;}
        public View getView(int position,View convert,ViewGroup parent){
            ImageView image=(convert instanceof ImageView)?(ImageView)convert:new ImageView(MainActivity.this);
            image.setLayoutParams(new GridView.LayoutParams(-1,dp(118))); image.setScaleType(ImageView.ScaleType.CENTER_CROP); image.setBackgroundColor(0xFFE0E5ED);
            MediaItem m=(MediaItem)getItem(position);
            try { image.setImageURI(m.uri); if(image.getDrawable()==null) image.setImageResource(android.R.drawable.ic_menu_gallery); } catch(Exception e){image.setImageResource(android.R.drawable.ic_menu_gallery);}
            image.setContentDescription(m.video?"ویدیو: "+m.name:"عکس: "+m.name);
            return image;
        }
    }
}
