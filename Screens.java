package com.ludom.vpn;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;

final class Screens {
    static final int BG=0xff090a0c,WHITE=0xffffffff,MUTED=0xffbabbc5,ACCENT=0xffff656b,RED=0xffff454c;
    final MainActivity a;
    final SharedPreferences prefs;
    final Set<String> stars;
    final Map<String,Bitmap> images=new HashMap<>();
    final List<String> codes,countries;
    final LinearLayout root,settings,home,servers;
    final FrameLayout pages;
    final TextView state,time,selected,current,sort,empty;
    private final TextView back,gear,best,brand,downRate,upRate,received,sent;
    private final LinearLayout dial;
    private final View rings;
    private final SpannableString title;
    private long session=-1;
    private Traffic counters=new Traffic();

    void traffic(long start,long at,long rx,long tx){
        if(start!=session){session=start;counters=new Traffic();}
        counters.sample(at,rx,tx);
        downRate.setText(Traffic.size(counters.down)+"/s");
        upRate.setText(Traffic.size(counters.up)+"/s");
        received.setText(Traffic.size(rx)+" total");
        sent.setText(Traffic.size(tx)+" total");
    }
    void noSample(){
        downRate.setText("\u2014");upRate.setText("\u2014");
    }
    TextView reading(int size,boolean bold){
        var t=label("",size,bold?WHITE:MUTED,bold);
        t.setSingleLine();
        t.setAutoSizeTextTypeUniformWithConfiguration(11,size,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        return t;
    }
    void metric(LinearLayout row,String title,int tint,TextView rate,TextView total){
        var col=line(true);
        add(col,label(title,14,tint,true),22,0);
        add(col,rate,32,3);
        add(col,total,22,1);
        flex(row,col,86);
    }
    void power(){
        if(a.busy)return;
        if(MainActivity.active!=null)a.change(null);
        else if(choice==null)a.sync();
        else a.connect(choice);
    }
    class Rings extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Rings(){super(Screens.this.a);}
        protected void onDraw(Canvas canvas){
            float x=getWidth()/2f,y=getHeight()/2f,r=y*.72f;
            int tint=lastUp?0xff50e0b1:RED;
            p.setStyle(Paint.Style.FILL);
            for(int n=2;n>=1;n--){
                p.setColor(tint);p.setAlpha(11);
                canvas.drawCircle(x,y,r*(1+n*.19f),p);
            }
            p.setColor(lastUp?0xff102320:0xff251417);canvas.drawCircle(x,y,r,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(5));p.setColor(tint);
            canvas.drawCircle(x,y,r,p);
            float cx=x+r*.71f,cy=y+r*.71f;
            p.setStyle(Paint.Style.FILL);p.setColor(WHITE);canvas.drawCircle(cx,cy,dp(23),p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(BG);
            float k=dp(8);
            if(lastUp){
                canvas.drawLine(cx-k,cy-k,cx+k,cy+k,p);
                canvas.drawLine(cx-k,cy+k,cx+k,cy-k,p);
            }else{
                canvas.drawArc(cx-k,cy-k,cx+k,cy+k,-50,280,false,p);
                canvas.drawLine(cx,cy-k-dp(2),cx,cy,p);
            }
        }
    }
    final EditText search;
    final ListView rows;
    final ArrayList<String> shown=new ArrayList<>();
    int page=1,order;
    String choice;
    boolean lastUp;

    int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(a);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER);
        return l;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(a);
        t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        return t;
    }
    void action(TextView t,Runnable r){
        t.setOnClickListener(v->{if(!a.busy)r.run();});
        t.setFocusable(true);
        var value=new android.util.TypedValue();
        a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,value,true);
        t.setForeground(a.getDrawable(value.resourceId));
    }
    GradientDrawable shape(int color,int border,int radius){
        GradientDrawable s=new GradientDrawable();s.setColor(color);s.setCornerRadius(dp(radius));
        if(border!=0)s.setStroke(dp(1),border);
        return s;
    }
    TextView button(String s,boolean primary,Runnable r){
        TextView t=label(s,16,primary?WHITE:ACCENT,true);
        action(t,r);
        GradientDrawable bg=shape(0xee101114,0xffed363d,10);
        if(primary){
            bg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xffed363d,0xffde262d,0xffbe1c22});
            bg.setCornerRadius(dp(10));
        }
        t.setBackground(bg);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(dp(14),0,dp(14),0);
        return t;
    }
    void add(LinearLayout parent,View v,int height,int margin){
        var lp=new LinearLayout.LayoutParams(-1,height<0?-2:dp(height));
        lp.topMargin=dp(margin);parent.addView(v,lp);
    }
    void flex(LinearLayout parent,View v,int height){parent.addView(v,new LinearLayout.LayoutParams(0,dp(height),1));}
    Bitmap image(String key){
        return images.computeIfAbsent(key,k->{
            try(InputStream in=a.getAssets().open(k+".png")){return BitmapFactory.decodeStream(in);}
            catch(IOException err){throw new IllegalStateException(err);}
        });
    }
    Drawable icon(String key,int size,int tint){
        Drawable d=new BitmapDrawable(a.getResources(),image(key)).mutate();
        d.setBounds(0,0,dp(size),dp(size));d.setTint(tint);return d;
    }
    int countryId(String name){
        int pos=-1;
        if(name!=null && name.matches("^[A-Z]{2}[ _-].*"))pos=codes.indexOf(name.substring(0,2));
        return pos;
    }
    String country(String name){
        int id=countryId(name);
        return id<0?"":countries.get(id);
    }
    void flag(TextView view,String name){
        int pos=countryId(name);
        Drawable d;
        if(pos<0)d=icon("servers",19,MUTED);
        else{
            d=new BitmapDrawable(a.getResources(),Bitmap.createBitmap(image("flags"),pos%16*64,pos/16*48,64,48));
            d.setBounds(0,0,dp(22),dp(16));
        }
        view.setCompoundDrawables(d,null,null,null);view.setCompoundDrawablePadding(dp(10));
    }
    private final ScrollView login;
    private final EditText email,password;
    private final TextView submit,feedback,identity;
    private final LinearLayout mast;
    boolean signedIn;

    EditText field(LinearLayout form,String name,int type,String hint){
        var title=label(name,14,WHITE,true);
        title.setGravity(Gravity.START);
        add(form,title,-1,18);
        var input=new EditText(a);
        input.setSingleLine();input.setInputType(type);
        input.setHintTextColor(MUTED);
        input.setTextSize(16);input.setTextColor(WHITE);
        input.setAutofillHints(hint);input.setSaveEnabled(false);
        input.setId(View.generateViewId());title.setLabelFor(input.getId());
        input.setPadding(dp(14),0,dp(14),0);
        input.setOnFocusChangeListener((v,focused)->v.setBackground(shape(0xff141519,focused?RED:0xff393b42,10)));
        input.setBackground(shape(0xff141519,0xff393b42,10));
        add(form,input,54,8);
        return input;
    }
    void website(String target){
        try{a.startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://vpn.ludomtech.com/#"+target)));}
        catch(ActivityNotFoundException e){feedback.setText("Open vpn.ludomtech.com in your browser.");}
    }
    void signIn(){
        if(a.busy)return;
        String name=email.getText().toString().trim();
        if(name.isEmpty()||password.length()==0){
            feedback.setText("Enter your email or username and password.");
            (name.isEmpty()?email:password).requestFocus();return;
        }
        if(name.contains("@"))name=name.toLowerCase(Locale.ROOT);
        hideKeyboard();
        feedback.setText("");submit.setText("Signing in...");
        email.setEnabled(false);password.setEnabled(false);submit.setEnabled(false);
        a.load(name,password.getText().toString());
    }
    void hideKeyboard(){
        a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
    }
    void restoring(){
        login.setVisibility(View.GONE);
        root.setVisibility(View.VISIBLE);
        root.requestApplyInsets();
    }
    void showLogin(String error){
        signedIn=false;
        password.setText("");
        email.setEnabled(true);password.setEnabled(true);submit.setEnabled(true);
        submit.setText("Sign in");feedback.setText(error);
        identity.setText("");
        root.setVisibility(View.GONE);login.setVisibility(View.VISIBLE);
        login.requestApplyInsets();
    }
    void showAccount(){
        signedIn=true;password.setText("");email.setText("");
        identity.setText(a.account.user);
        login.setVisibility(View.GONE);root.setVisibility(View.VISIBLE);
        root.requestApplyInsets();open(1);
    }

    Screens(MainActivity owner){
        a=owner;
        prefs=a.getSharedPreferences("appearance",0);
        stars=new HashSet<>(prefs.getStringSet("stars",Collections.emptySet()));
        choice=prefs.getString("choice",null);
        order=prefs.getInt("order",0);
        try(InputStream in=a.getAssets().open("codes.txt")){codes=Arrays.asList(new String(in.readAllBytes()).split(" "));}
        catch(IOException err){throw new IllegalStateException(err);}
        try(InputStream in=a.getAssets().open("countries.txt")){countries=Arrays.asList(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).split("\n"));}
        catch(IOException err){throw new IllegalStateException(err);}
        FrameLayout scene=new FrameLayout(a);
        scene.setBackgroundColor(BG);
        ImageView globe=new ImageView(a);
        globe.setScaleType(ImageView.ScaleType.FIT_XY);
        globe.setImageBitmap(image("globe"));
        globe.setColorFilter(new ColorMatrixColorFilter(new float[]{
            0,0,.85f,0,0, 0,0,.16f,0,7, 0,0,.21f,0,8, 0,0,0,1,0}));
        scene.addView(globe,new FrameLayout.LayoutParams(-1,dp(412)));
        root=line(true);scene.addView(root,new FrameLayout.LayoutParams(-1,-1));
        root.setBackgroundColor(BG);
        LinearLayout top=line(false);
        back=label("\u00d7",30,WHITE,false);back.setContentDescription("Close");
        action(back,()->open(1));top.addView(back,dp(54),dp(54));
        title=new SpannableString("LUDOM VPN");
        title.setSpan(new android.text.style.ForegroundColorSpan(RED),6,9,0);
        brand=label("",19,WHITE,true);brand.setLetterSpacing(.03f);
        flex(top,brand,54);
        gear=label("",16,WHITE,true);gear.setContentDescription("Settings");
        gear.setCompoundDrawables(icon("settings",22,WHITE),null,null,null);gear.setPadding(dp(14),0,0,0);
        action(gear,()->open(0));top.addView(gear,dp(54),dp(54));add(root,top,54,0);
        pages=new FrameLayout(a);root.addView(pages,new LinearLayout.LayoutParams(-1,0,1));
        settings=line(true);home=line(true);servers=line(true);
        for(var section:new LinearLayout[]{settings,home}){
            section.setPadding(dp(26),dp(12),dp(26),dp(14));
            ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);
            scroll.addView(section);pages.addView(scroll);
        }
        pages.addView(servers,new FrameLayout.LayoutParams(-1,-1));
        home.setPadding(0,dp(2),0,dp(6));
        var stage=new FrameLayout(a);
        rings=new Rings();
        stage.addView(rings,new FrameLayout.LayoutParams(-1,-1));
        dial=line(true);
        state=label("",18,WHITE,true);
        time=label("",16,MUTED,false);time.setTypeface(Typeface.MONOSPACE);
        add(dial,state,-1,0);add(dial,time,-1,7);
        stage.addView(dial,new FrameLayout.LayoutParams(-1,-1));
        stage.setOnClickListener(v->power());stage.setFocusable(true);
        stage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        home.addView(stage,new LinearLayout.LayoutParams(-1,dp(290)));
        home.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int h=Math.min(dp(344),Math.min(r-l,Math.max(dp(200),((View)v.getParent()).getHeight()-dp(256))));
            if(stage.getLayoutParams().height!=h){
                stage.getLayoutParams().height=h;stage.post(stage::requestLayout);
            }
        });
        var stats=line(false);
        downRate=reading(21,true);upRate=reading(21,true);
        received=reading(14,false);sent=reading(14,false);
        metric(stats,"\u2193  Download",0xff50e0b1,downRate,received);
        View separator=new View(a);separator.setBackgroundColor(0xff34353b);
        stats.addView(separator,dp(1),dp(58));
        metric(stats,"\u2191  Upload",ACCENT,upRate,sent);
        stats.setPadding(dp(12),0,dp(12),0);
        add(home,stats,86,14);
        var picker=line(true);picker.setPadding(dp(24),0,dp(24),0);
        add(picker,label("Server location",14,MUTED,false),22,0);
        selected=button("",false,()->{if(a.ready())open(2);});
        selected.setBackground(shape(0xff16171b,0xff303137,14));selected.setTextColor(WHITE);
        add(picker,selected,54,8);
        best=label("Best ping",15,ACCENT,true);
        action(best,this::bestPing);add(picker,best,46,2);
        add(home,picker,-1,22);
        settings.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        var card=line(true);card.setPadding(dp(18),dp(18),dp(18),dp(18));
        card.setBackground(shape(0xf5141519,0xff38393f,16));
        var accountLabel=label("Signed in as",14,MUTED,false);accountLabel.setGravity(Gravity.START);
        add(card,accountLabel,-1,0);
        identity=label("",17,WHITE,true);identity.setGravity(Gravity.START);add(card,identity,-1,7);
        add(card,button("Refresh servers",true,a::sync),50,20);
        add(settings,card,-1,22);
        var about=label("App updates",16,WHITE,true);about.setGravity(Gravity.START);
        add(settings,about,-1,28);
        a.layout=settings;
        a.updater=new UpdateUI(a);
        add(settings,button("Sign out",false,a::signOut),50,26);
        add(settings,label("Ludom VPN   ·   PotatoRui",13,MUTED,false),-1,20);
        servers.setPadding(dp(17),0,dp(17),0);
        search=new EditText(a);search.setHint("Search servers");search.setHintTextColor(MUTED);search.setTextColor(WHITE);
        search.setTextSize(16);search.setSingleLine();search.setPadding(dp(16),0,dp(12),0);search.setBackground(shape(0xff121317,0xff51252a,12));
        add(servers,search,48,14);
        current=label("",15,WHITE,true);current.setSingleLine();current.setEllipsize(TextUtils.TruncateAt.END);current.setGravity(Gravity.CENTER_VERTICAL);
        action(current,()->open(1));add(servers,current,48,4);
        LinearLayout filters=line(false);
        var available=label("Available servers",15,WHITE,true);available.setGravity(Gravity.CENTER_VERTICAL);flex(filters,available,46);
        sort=label("",14,ACCENT,true);action(sort,()->{order=(order+1)%3;prefs.edit().putInt("order",order).apply();filter();});
        filters.addView(sort,dp(130),dp(46));add(servers,filters,46,0);
        rows=new ListView(a);rows.setDivider(null);rows.setBackgroundColor(0xef090a0c);
        servers.addView(rows,new LinearLayout.LayoutParams(-1,0,1));
        empty=label("",15,MUTED,false);servers.addView(empty,new LinearLayout.LayoutParams(-1,0,1));rows.setEmptyView(empty);
        rows.setAdapter(new BaseAdapter(){
            public int getCount(){return shown.size();}
            public String getItem(int i){return shown.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                String n=getItem(i);
                var row=line(false);
                var name=label(n,15,n.equals(choice)?RED:WHITE,true);
                name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.CENTER_VERTICAL);
                flag(name,n);action(name,()->choose(n));flex(row,name,58);
                int ms=a.results.getOrDefault(n,-2);
                var ping=label(ms==-2?"—":ms<0?"N/A":ms+" ms",13,ms<0?MUTED:ms<80?0xff50e0b1:RED,false);
                action(ping,()->choose(n));row.addView(ping,dp(66),dp(58));
                var star=label(stars.contains(n)?"★":"☆",26,stars.contains(n)?RED:MUTED,false);
                star.setContentDescription("Favorite "+n);action(star,()->{
                    if(!stars.add(n))stars.remove(n);
                    prefs.edit().putStringSet("stars",new HashSet<>(stars)).apply();filter();
                });row.addView(star,dp(48),dp(58));return row;
            }
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable s){filter();}
        });
        var tools=line(false);
        flex(tools,button("Refresh",false,a::sync),46);tools.addView(new View(a),dp(10),1);
        flex(tools,button("Test ping",true,()->{if(!a.names.isEmpty())a.test(false);else a.sync();}),46);
        add(servers,tools,46,6);
        a.status=label("",13,MUTED,false);a.status.setMaxLines(2);a.status.setEllipsize(TextUtils.TruncateAt.END);add(root,a.status,36,0);
        a.status.setVisibility(View.GONE);
        a.status.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                a.status.setVisibility(s.length()==0?View.GONE:View.VISIBLE);
            }
            public void afterTextChanged(Editable s){}
        });
        root.setOnApplyWindowInsetsListener((v,insets)->{
            boolean typing=insets.isVisible(WindowInsets.Type.ime());
            boolean compact=typing||a.getResources().getConfiguration().screenHeightDp<460;
            top.setVisibility(typing?View.GONE:View.VISIBLE);
            tools.setVisibility(typing?View.GONE:View.VISIBLE);
            current.setVisibility(compact?View.GONE:View.VISIBLE);
            a.status.setVisibility(typing||a.status.length()==0?View.GONE:View.VISIBLE);
            var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            root.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        login=new ScrollView(a);
        login.setFillViewport(true);login.setVerticalScrollBarEnabled(false);
        scene.addView(login,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout form=line(true);
        form.setFocusableInTouchMode(true);
        form.setPadding(dp(26),dp(24),dp(26),dp(24));
        login.addView(form,new ScrollView.LayoutParams(-1,-2));
        mast=line(true);
        var mark=new ImageView(a);
        mark.setImageDrawable(a.getApplicationInfo().loadIcon(a.getPackageManager()));
        mark.setBackground(shape(0xff101114,0,21));
        mark.setClipToOutline(true);
        mast.addView(mark,dp(84),dp(84));
        var logoText=label("",24,WHITE,true);logoText.setText(title);logoText.setLetterSpacing(.04f);
        add(mast,logoText,-1,14);
        add(form,mast,-1,0);
        var heading=label("Sign in",30,WHITE,true);heading.setGravity(Gravity.START);
        add(form,heading,-1,32);
        email=field(form,"Email or username",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,View.AUTOFILL_HINT_USERNAME);
        password=field(form,"Password",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,View.AUTOFILL_HINT_PASSWORD);
        email.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        email.setNextFocusForwardId(password.getId());
        password.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        password.setOnEditorActionListener((v,id,event)->{
            if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
            signIn();return true;
        });
        var forgot=label("Forgot password?",14,ACCENT,true);
        forgot.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        action(forgot,()->website("forgot"));add(form,forgot,48,0);
        submit=button("Sign in",true,this::signIn);add(form,submit,54,4);
        feedback=label("",14,ACCENT,false);
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(form,feedback,-1,10);
        var register=label("Create an account",15,WHITE,true);
        action(register,()->website("register"));add(form,register,48,0);
        login.setOnApplyWindowInsetsListener((v,insets)->{
            var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            int side=Math.max(0,(scene.getWidth()-bars.left-bars.right-dp(480))/2);
            login.setPadding(bars.left+side,bars.top,bars.right+side,bars.bottom);
            boolean compact=insets.getInsets(WindowInsets.Type.ime()).bottom>0&&insets.isVisible(WindowInsets.Type.ime());
            int space=a.getResources().getDisplayMetrics().heightPixels-bars.top-bars.bottom;
            boolean small=space<dp(630);
            mark.setVisibility(small?View.GONE:View.VISIBLE);
            form.setPadding(dp(26),dp(small?6:24),dp(26),dp(small?6:24));
            for(EditText field:new EditText[]{email,password}){
                TextView label=(TextView)form.getChildAt(form.indexOfChild(field)-1);
                label.setVisibility(compact&&small?View.GONE:View.VISIBLE);
                field.setHint(compact&&small?label.getText():null);
            }
            forgot.setVisibility(compact&&small?View.GONE:View.VISIBLE);
            register.setVisibility(compact&&small?View.GONE:View.VISIBLE);
            var submitParams=(LinearLayout.LayoutParams)submit.getLayoutParams();
            submitParams.topMargin=dp(compact&&small?14:4);
            submit.setLayoutParams(submitParams);
            mast.setVisibility(compact?View.GONE:View.VISIBLE);
            heading.setVisibility(compact?View.GONE:View.VISIBLE);
            if(!compact)login.scrollTo(0,0);
            if(compact)login.post(()->{
                View focus=login.findFocus();
                if(focus==email||focus==password)focus.requestRectangleOnScreen(new Rect(0,0,focus.getWidth(),focus.getHeight()+dp(10)),true);
            });
            return insets;
        });
        login.setVisibility(View.GONE);
        a.setContentView(scene);
        open(1);
        if(MainActivity.active==null)showLogin("");
    }

    void bestPing(){if(a.names.isEmpty())a.sync();else a.test(true);}
    void choose(String n){
        if(!a.ready())return;
        choice=n;refresh(n);open(1);
    }
    void open(int i){
        if(!signedIn)i=1;
        if(i!=page&&!a.busy)a.status.setText("");
        page=i;
        if(i!=2){
            search.clearFocus();
            a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
        }
        brand.setText(i==1?title:i==2?"Select location":"Settings");
        back.setVisibility(i==1?View.INVISIBLE:View.VISIBLE);
        gear.setVisibility(i==1&&signedIn?View.VISIBLE:View.INVISIBLE);
        for(int j=0;j<3;j++)pages.getChildAt(j).setVisibility(i==j?View.VISIBLE:View.GONE);
    }
    void refresh(String next){
        if(next!=null)choice=next;else if(choice==null)choice=prefs.getString("choice",null);
        if(!a.names.contains(choice))choice=a.names.isEmpty()?null:a.names.get(0);
        if(!a.names.isEmpty())stars.retainAll(a.names);
        if(!a.names.isEmpty())prefs.edit().putString("choice",choice).putStringSet("stars",new HashSet<>(stars)).apply();
        filter();render();
    }
    void filter(){
        if(a.names==null)return;
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for(String n:a.names)if((n+" "+country(n)).toLowerCase(Locale.ROOT).contains(q))shown.add(n);
        if(order==0)shown.sort(Comparator.comparing(this::country));
        if(order==1)shown.sort(Comparator.comparingInt(n->stars.contains(n)?0:1));
        if(order==2)shown.sort(Comparator.comparingInt(n->{int v=a.results.getOrDefault(n,-1);return v<0?Integer.MAX_VALUE:v;}));
        sort.setText(new String[]{"↕  Country","↕  Favorites","↕  Ping"}[order]);
        empty.setText(a.names.isEmpty()?"No servers available. Try Refresh.":"No matching servers.");
        ((BaseAdapter)rows.getAdapter()).notifyDataSetChanged();
    }
    void render(){
        lastUp=MainActivity.active!=null;
        String name=lastUp?MainActivity.active:choice;
        state.setText(lastUp?"Connected":choice==null?"Refresh":"Connect");
        ((View)dial.getParent()).setContentDescription(lastUp?"Connected. Disconnect":"Disconnected. "+state.getText());
        rings.invalidate();
        selected.setText(name==null?"Choose a server":name);flag(selected,name);
        var chevron=new android.graphics.drawable.ShapeDrawable(new android.graphics.drawable.shapes.RectShape()){
            public void draw(Canvas c){
                var bounds=getBounds();Paint pen=getPaint();
                pen.setColor(MUTED);pen.setStrokeWidth(dp(2));pen.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(bounds.left,bounds.top+dp(7),bounds.left+dp(6),bounds.top+dp(1),pen);
                c.drawLine(bounds.left+dp(6),bounds.top+dp(1),bounds.left+dp(12),bounds.top+dp(7),pen);
            }
        };
        chevron.setBounds(0,0,dp(14),dp(10));
        selected.setCompoundDrawables(selected.getCompoundDrawables()[0],null,lastUp?null:chevron,null);
        current.setText(name==null?"No server selected":"Current: "+name);flag(current,name);
        best.setVisibility(lastUp?View.INVISIBLE:View.VISIBLE);
        if(!lastUp){
            session=-1;
            downRate.setText("0 B/s");upRate.setText("0 B/s");
            received.setText("0 B total");sent.setText("0 B total");
        }else if(session!=MainActivity.since){
            noSample();received.setText("\u2014");sent.setText("\u2014");
        }
        clock();
    }
    void clock(){
        long secs=MainActivity.active==null?0:Math.max(0,SystemClock.elapsedRealtime()-MainActivity.since)/1000;
        time.setText(String.format(Locale.ROOT,"%02d:%02d:%02d",secs/3600,secs/60%60,secs%60));
    }
}
