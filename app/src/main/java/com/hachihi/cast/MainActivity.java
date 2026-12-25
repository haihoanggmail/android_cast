package com.hachihi.cast;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Bitmap;
import com.google.zxing.common.BitMatrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private static final int CAPTURE=100;
    private boolean dark, english, fullscreen, requesting;
    private int bg,panel,fg,muted,border,blue;
    private LinearLayout root;
    private TextView state,address,pin,details;
    private Button start,stop,copy,share,qrButton;
    private Spinner quality;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){public void run(){renderState();handler.postDelayed(this,700);}};
    private android.content.SharedPreferences prefs;
    private String t(String vi,String en){return english?en:vi;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);prefs=getSharedPreferences("ui",MODE_PRIVATE);
        dark=prefs.getBoolean("dark",false);english=prefs.getBoolean("english",false);
        requesting=saved!=null&&saved.getBoolean("requesting");
        build();handleTile(getIntent());
    }
    @Override public void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleTile(intent);}
    private void handleTile(Intent intent){
        if(intent!=null&&intent.getBooleanExtra("tile",false)){intent.removeExtra("tile");handler.postDelayed(()->{if(!CastService.running&&!requesting&&!isFinishing())requestCapture();},200);}
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putBoolean("requesting",requesting);super.onSaveInstanceState(out);}
    @Override public void onResume(){super.onResume();handler.removeCallbacks(poll);handler.post(poll);}
    @Override public void onPause(){handler.removeCallbacks(poll);super.onPause();}
    private GradientDrawable rounded(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView text(String content,int sp,int color,boolean bold){
        TextView v=new TextView(this);v.setText(content);v.setTextSize(sp);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setLineSpacing(dp(2),1);return v;
    }
    private void add(LinearLayout layout,View v,int top){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(top);layout.addView(v,lp);
    }
    private LinearLayout section(){
        LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(18),dp(16),dp(18),dp(16));
        p.setBackground(rounded(panel,border,16));return p;
    }
    private Button button(String s,boolean primary,View.OnClickListener listener){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);
        b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setTextColor(primary?Color.WHITE:fg);
        b.setBackgroundTintList(ColorStateList.valueOf(primary?blue:panel));b.setOnClickListener(listener);return b;
    }
    private LinearLayout row(){LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.HORIZONTAL);p.setGravity(Gravity.CENTER_VERTICAL);return p;}
    private void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),0,dp(2),0);r.addView(v,p);}
    private void colors(){
        bg=Color.parseColor(dark?"#101827":"#F3F7FE");
        panel=Color.parseColor(dark?"#1D2B41":"#FFFFFF");
        fg=Color.parseColor(dark?"#EDF5FF":"#152B49");
        muted=Color.parseColor(dark?"#AAC0DD":"#536B88");
        border=Color.parseColor(dark?"#344962":"#D9E5F4");blue=Color.parseColor(dark?"#2779E7":"#1768DC");
    }
    private void build(){
        colors();
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        int flags=dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(fullscreen) flags|=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(bg);scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(root);
        setContentView(scroll);
        LinearLayout toolbar=row();
        TextView brand=text("HACHIHI Cast",21,fg,true);
        toolbar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button lang=button(english?"VI":"EN",false,v->{english=!english;prefs.edit().putBoolean("english",english).apply();build();});
        Button theme=button(dark?"☀":"☾",false,v->{dark=!dark;prefs.edit().putBoolean("dark",dark).apply();build();});
        Button full=button(fullscreen?"↙":"⛶",false,v->{fullscreen=!fullscreen;build();});
        lang.setContentDescription(t("Đổi ngôn ngữ","Language"));theme.setContentDescription(t("Đổi giao diện","Theme"));full.setContentDescription(t("Toàn màn hình","Fullscreen"));
        toolbar.addView(lang,new LinearLayout.LayoutParams(dp(48),dp(44)));toolbar.addView(theme,new LinearLayout.LayoutParams(dp(48),dp(44)));toolbar.addView(full,new LinearLayout.LayoutParams(dp(48),dp(44)));add(root,toolbar,0);
        add(root,text(t("Chiếu màn hình điện thoại lên máy tính","Mirror your phone to a computer"),25,fg,true),18);
        add(root,text(t("Cùng mạng Wi-Fi • PC chỉ cần trình duyệt","Same Wi-Fi • No PC installation"),14,muted,false),8);
        LinearLayout hero=section();
        state=text("",15,blue,true);add(hero,state,0);
        address=text("",22,fg,true);address.setTextIsSelectable(true);add(hero,address,10);
        pin=text("",24,fg,true);pin.setTextIsSelectable(true);add(hero,pin,6);
        details=text("",13,muted,false);add(hero,details,8);
        LinearLayout actions=row();copy=button(t("Sao chép URL","Copy URL"),false,v->copyUrl());share=button(t("Chia sẻ URL","Share URL"),false,v->shareUrl());
        weighted(actions,copy);weighted(actions,share);add(hero,actions,8);
        qrButton=button(t("Hiển thị QR địa chỉ LAN","Show LAN QR"),false,v->showQr());add(hero,qrButton,4);
        add(root,hero,18);
        LinearLayout controls=section();
        add(controls,text(t("Chất lượng hình ảnh","Video quality"),15,fg,true),0);
        quality=new Spinner(this);String[] opts=english?new String[]{"Economy • 960 px / 20 fps","Balanced • 1280 px / 30 fps","High • 1920 px / 30 fps"}:new String[]{"Tiết kiệm • 960 px / 20 fps","Cân bằng • 1280 px / 30 fps","Cao • 1920 px / 30 fps"};
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,opts){
            @Override public View getView(int position,View convertView,android.view.ViewGroup parent){TextView view=(TextView)super.getView(position,convertView,parent);view.setTextColor(fg);view.setTextSize(14);return view;}
            @Override public View getDropDownView(int position,View convertView,android.view.ViewGroup parent){TextView view=(TextView)super.getDropDownView(position,convertView,parent);view.setBackgroundColor(panel);view.setTextColor(fg);return view;}
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);quality.setAdapter(adapter);quality.setSelection(prefs.getInt("quality",1));quality.setBackgroundTintList(ColorStateList.valueOf(blue));add(controls,quality,8);
        start=button(t("BẮT ĐẦU CHIA SẺ","START SCREEN SHARING"),true,v->requestCapture());start.setTextSize(18);start.setMinHeight(dp(64));add(controls,start,12);
        stop=button(t("Dừng chia sẻ","Stop sharing"),false,v->startService(new Intent(this,CastService.class).setAction(CastService.STOP)));add(controls,stop,4);
        add(root,controls,12);
        LinearLayout instructions=section();
        add(instructions,text(t("Cách kết nối","Connect"),18,fg,true),0);
        add(instructions,text(t("1. Bấm Bắt đầu và xác nhận quyền Android.\n2. Trên PC, mở địa chỉ trên màn hình bằng Chrome/Edge.\n3. Nhập PIN và kết nối. Có thể dùng công cụ tìm LAN trên Windows.","1. Tap Start and confirm the Android prompt.\n2. On PC, open the displayed address in Chrome/Edge.\n3. Enter PIN and connect. Optional Windows LAN finder."),14,muted,false),8);
        add(root,instructions,12);
        LinearLayout menus=row();
        weighted(menus,button(t("Hướng dẫn","Help"),false,v->info(0)));weighted(menus,button(t("Giới thiệu","About"),false,v->info(1)));weighted(menus,button(t("Điều khoản","Terms"),false,v->info(2)));add(root,menus,12);
        add(root,button(t("Góp ý / báo lỗi","Feedback"),false,v->feedback()),4);
        add(root,text("v1.0.1 • "+t("Miễn phí · Không quảng cáo · LAN","Free · No ads · LAN"),12,muted,false),8);
        renderState();
    }
    private void renderState(){
        if(state==null)return;
        boolean busy=CastService.running, ready=CastService.ready;
        String s=CastService.status;
        String label="VIEWER".equals(s)?t("Đã ghép nối","Viewer paired"):"WAITING".equals(s)?t("Đang chờ PC","Waiting for PC"):"STARTING".equals(s)?t("Đang khởi tạo","Starting"):"STOPPING".equals(s)?t("Đang dừng","Stopping"):t("Chưa chia sẻ","Not sharing");
        state.setText(label);
        address.setText(ready?CastService.url:t("Địa chỉ PC sẽ hiện ở đây","PC address appears here"));
        pin.setText(ready?"PIN  "+CastService.pin:"PIN  • • • • • •");
        details.setText(ready?t("Trạng thái WebRTC: ","WebRTC status: ")+CastService.peer:!CastService.error.isEmpty()?t("Chẩn đoán: ","Diagnostics: ")+CastService.error:t("Không dùng máy chủ bên ngoài. Chỉ chia sẻ trên LAN tin cậy. Tự dừng sau 2 phút không có máy xem.","No external server. Use trusted LAN only. Stops after 2 min without a viewer."));
        start.setEnabled(!busy&&!requesting);quality.setEnabled(!busy&&!requesting);stop.setEnabled(busy);
        copy.setEnabled(ready);share.setEnabled(ready);qrButton.setEnabled(ready);
        start.setAlpha(start.isEnabled()?1f:.55f);stop.setAlpha(stop.isEnabled()?1f:.55f);
    }
    private void requestCapture(){
        if(requesting||CastService.running)return;
        if(Lan.find(this)==null){
            new AlertDialog.Builder(this).setTitle(t("Chưa có Wi-Fi","No Wi-Fi"))
                .setMessage(t("Kết nối điện thoại và PC vào cùng mạng Wi-Fi có IPv4.","Connect your phone and PC to the same Wi-Fi with IPv4.")).setPositiveButton("OK",null).show();return;
        }
        prefs.edit().putInt("quality",quality.getSelectedItemPosition()).apply();requesting=true;renderState();
        try{MediaProjectionManager m=getSystemService(MediaProjectionManager.class);startActivityForResult(m.createScreenCaptureIntent(),CAPTURE);}
        catch(Exception e){requesting=false;renderState();Toast.makeText(this,t("Không mở được quyền ghi màn hình","Could not request screen capture"),Toast.LENGTH_LONG).show();}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=CAPTURE)return;
        requesting=false;
        if(result==RESULT_OK&&data!=null){
            Intent intent=new Intent(this,CastService.class).setAction(CastService.START).putExtra(CastService.DATA,data).putExtra(CastService.QUALITY,prefs.getInt("quality",1));
            try{if(Build.VERSION.SDK_INT>=26)startForegroundService(intent);else startService(intent);}
            catch(Exception e){CastService.error=e.getClass().getSimpleName();}
        }else Toast.makeText(this,t("Bạn chưa cho phép chia sẻ","Screen capture not approved"),Toast.LENGTH_SHORT).show();
        renderState();
    }
    private void copyUrl(){if(!CastService.ready)return;android.content.ClipboardManager c=getSystemService(android.content.ClipboardManager.class);c.setPrimaryClip(ClipData.newPlainText("HACHIHI Cast",CastService.url));Toast.makeText(this,t("Đã sao chép URL","URL copied"),Toast.LENGTH_SHORT).show();}
    private void shareUrl(){if(!CastService.ready)return;startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,CastService.url),t("Chia sẻ địa chỉ","Share address")));}
    private void showQr(){
        if(!CastService.ready)return;
        try{
            String url=LanQr.viewerUrl(CastService.url);
            int size=dp(220);
            BitMatrix bits=LanQr.encode(url,size);
            int[] pixels=new int[bits.getWidth()*bits.getHeight()];
            for(int y=0;y<bits.getHeight();y++)for(int x=0;x<bits.getWidth();x++)
                pixels[y*bits.getWidth()+x]=bits.get(x,y)?Color.BLACK:Color.WHITE;
            Bitmap bitmap=Bitmap.createBitmap(pixels,bits.getWidth(),bits.getHeight(),Bitmap.Config.ARGB_8888);
            LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(16),dp(12),dp(16),dp(12));content.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView image=new ImageView(this);image.setImageBitmap(bitmap);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackgroundColor(Color.WHITE);image.setContentDescription(t("QR địa chỉ LAN","LAN address QR"));
            content.addView(image,new LinearLayout.LayoutParams(dp(220),dp(220)));
            TextView link=text(url,15,fg,true);link.setTextIsSelectable(true);link.setGravity(Gravity.CENTER_HORIZONTAL);add(content,link,10);
            add(content,text(t("Quét từ thiết bị xem cùng LAN. QR chỉ chứa URL, vẫn cần PIN.","Scan with a viewer on the same LAN. QR contains the URL only; PIN is still required."),13,muted,false),8);
            ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(panel);scroll.addView(content);
            new AlertDialog.Builder(this).setTitle(t("QR địa chỉ LAN","LAN address QR")).setView(scroll)
                .setPositiveButton(t("Đóng","Close"),null).show();
        }catch(Exception e){Toast.makeText(this,t("Không tạo được QR. Hãy sao chép URL.","Could not generate QR. Copy the URL instead."),Toast.LENGTH_LONG).show();}
    }
    private void feedback(){
        final EditText notes=new EditText(this);notes.setHint(t("Nội dung góp ý","Feedback"));notes.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        notes.setMinLines(3);notes.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4000)});
        new AlertDialog.Builder(this).setTitle(t("Góp ý / báo lỗi","Feedback"))
            .setMessage(t("Không tự gửi dữ liệu ra ngoài. Sao chép nội dung hoặc mở form online khi có Internet.","Nothing is sent automatically. Copy feedback or open the online form when Internet is available."))
            .setView(notes)
            .setPositiveButton(t("Sao chép","Copy"),(d,w)->{
                String report="HACHIHI Cast 1.0.1\n\n"+notes.getText().toString();
                android.content.ClipboardManager clipboard=getSystemService(android.content.ClipboardManager.class);
                clipboard.setPrimaryClip(ClipData.newPlainText("HACHIHI Cast feedback",report));
                Toast.makeText(this,t("Đã sao chép góp ý","Feedback copied"),Toast.LENGTH_SHORT).show();
            })
            .setNeutralButton(t("Form online","Online form"),(d,w)->new AlertDialog.Builder(this)
                .setMessage(t("Mở Google Form qua Internet? Nội dung không tự gửi.","Open Google Form via Internet? Feedback is not submitted automatically."))
                .setPositiveButton(t("Mở","Open"),(x,y)->{
                    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://forms.gle/A5tALBJdtuPisvLv5")));}
                    catch(Exception e){Toast.makeText(this,t("Cần trình duyệt và Internet.","Browser and Internet required."),Toast.LENGTH_LONG).show();}
                }).setNegativeButton(t("Hủy","Cancel"),null).show())
            .setNegativeButton(t("Đóng","Close"),null).show();
    }
    private void info(int which){
        String title,msg;
        if(which==0){title=t("Hướng dẫn","Help");msg=t("Cùng Wi-Fi; không dùng mạng khách có cách ly. Mở Chrome/Edge trên PC, nhập URL và PIN. Dừng trên điện thoại hoặc thông báo. Có thể thêm ô HACHIHI Cast vào thanh công cụ nhanh Android bằng chức năng chỉnh sửa ô. Android yêu cầu xác nhận mỗi phiên. Bản này chưa có âm thanh hoặc điều khiển từ PC. Nội dung bảo vệ có thể đen màn hình.","Use the same Wi-Fi; avoid isolated guest networks. Open Chrome/Edge on PC, enter URL and PIN. Stop on phone or notification. Add HACHIHI Cast using Android Quick Settings edit. Android requires consent each session. This version does not capture audio or enable remote control. Protected content may show black.");}
        else if(which==1){title=t("Giới thiệu","About");msg=t("HACHIHI Cast 1.0.1 • POC nhận màn hình 1 máy xem. Không tài khoản, quảng cáo, phí hay máy chủ trung gian. Video WebRTC, ghép nối HTTP nội bộ. HTML/CSS/JS/QR/icon được đóng gói đầy đủ. Góp ý ngoại tuyến hoặc mở form online tùy chọn.","HACHIHI Cast 1.0.1 • single-viewer screen mirroring POC. No account, ads, fee or relay. WebRTC video, local HTTP signaling. HTML/CSS/JS/QR/icons are packaged locally. Offline feedback, optional online form.");}
        else{title=t("Điều khoản sử dụng","Terms");msg=t("Chỉ chiếu màn hình khi bạn có quyền và đồng ý. Không dùng với Wi-Fi công cộng: PIN và tín hiệu ghép nối qua HTTP không mã hóa. Ứng dụng không lưu video, không gửi dữ liệu lên cloud, nhưng bên xem có thể ghi lại hình ảnh. Không cam kết mọi thiết bị tương thích. Dừng chia sẻ trước khi xem thông tin nhạy cảm.","Only share screens you are authorized to share. Avoid public Wi-Fi: PIN and signaling use unencrypted HTTP. The app does not store video or send it to cloud, but viewers may record it. Device compatibility is not guaranteed. Stop sharing before viewing sensitive data.");}
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK",null).show();
    }
}
