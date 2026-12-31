package fr.animesync.partage;

import android.graphics.drawable.Drawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import org.json.JSONArray;

/** Search entry shared by the homepage, results and the season attachment picker. */
final class SearchBar {
    interface Listener {
        void changing();
        void search(String term,boolean submitted);
    }
    private final StudioScreen screen;
    private final Listener listener;
    private final EditText input;
    private final Button clear;
    private final LinearLayout history;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Runnable search=()->dispatch(false);
    private boolean syncing;

    SearchBar(StudioScreen screen,Listener listener) {
        this.screen=screen;
        this.listener=listener;
        LinearLayout row=screen.line(screen.page);
        input=screen.field(row,screen.getIntent().hasExtra("attach")?"Rechercher un animé…":"Animé ou manhwa…","",502,InputType.TYPE_CLASS_TEXT);
        input.setSaveEnabled(false);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        input.setContentDescription(screen.getIntent().hasExtra("attach")?"Rechercher un animé":"Rechercher un animé ou un manhwa");
        Drawable glass=screen.getDrawable(R.drawable.ic_search).mutate();
        glass.setTint(screen.ui.muted);
        glass.setBounds(0,0,screen.dp(19),screen.dp(19));
        input.setCompoundDrawablesRelative(glass,null,null,null);
        input.setCompoundDrawablePadding(screen.dp(9));
        screen.expand(input);
        clear=screen.chip(row,"Effacer",false,()->{input.setText("");input.requestFocus();dispatch(false);});
        clear.setContentDescription("Effacer la recherche");
        clear.setVisibility(View.GONE);
        history=screen.column();
        screen.page.addView(history);
        input.setOnFocusChangeListener((v,focused)->recent());
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable text) {
                clear.setVisibility(text.length()==0?View.GONE:View.VISIBLE);
                if(syncing)return;
                cancel();
                listener.changing();
                recent();
                timer.postDelayed(search,350);
            }
        });
        input.setOnEditorActionListener((v,action,event)->{
            if(action!=EditorInfo.IME_ACTION_SEARCH && !(event!=null && event.getKeyCode()==KeyEvent.KEYCODE_ENTER && event.getAction()==KeyEvent.ACTION_DOWN))return false;
            dispatch(true);
            return true;
        });
    }

    private void recent(){
        history.removeAllViews();
        if(!input.hasFocus()||input.length()>0)return;
        JSONArray terms=DiscoverFilter.recent(screen.settings);
        if(terms.length()==0)return;
        LinearLayout row=screen.rail(history);
        for(int i=0;i<terms.length();i++){
            String value=terms.optString(i);
            screen.chip(row,value,false,()->{sync(value);dispatch(true);});
        }
        screen.chip(row,"Vider l’historique",false,()->{
            screen.settings.edit().remove("recent").apply();
            recent();
        });
    }
    void cancel(){timer.removeCallbacks(search);}
    String value(){return input.getText().toString().trim();}
    void sync(String value){
        cancel();
        if(value().equals(value))return;
        syncing=true;
        input.setText(value);
        input.setSelection(input.length());
        syncing=false;
        recent();
    }
    void hideKeyboard(){
        screen.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        screen.page.requestFocus();
    }
    private void dispatch(boolean submitted){
        cancel();
        String term=value();
        if(submitted) {
            DiscoverFilter.remember(screen.settings,term);
            hideKeyboard();
        }
        listener.search(term,submitted);
    }
}
