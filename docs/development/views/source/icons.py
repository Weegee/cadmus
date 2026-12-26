"""Turns the vector drawables of Cadmus into icons.js for the drafts. Usage: icons.py RES_DRAWABLE"""
import re,sys,json,pathlib
N=dict(globe='ic_settings_languages',write='ic_settings_correction',swipe='ic_settings_gesture',keys='ic_settings_layout',look='ic_settings_appearance',tune='ic_settings_preferences',book='ic_dictionary',tools='ic_settings_advanced',info='ic_settings_about',back='ic_arrow_back',clip='sym_keyboard_clipboard_rounded',copy='sym_keyboard_copy_rounded',cut='sym_keyboard_cut_rounded',paste='sym_keyboard_paste_rounded',undo='ic_undo_rounded',selall='ic_select_all_rounded',sel='ic_select_rounded',left='ic_arrow_left_rounded',right='ic_arrow_right_rounded',up='ic_dpad_up_rounded',down='ic_dpad_down_rounded',pin='ic_clipboard_pin_rounded',bin='ic_bin_rounded',edit='ic_edit',close='ic_close_rounded',plus='ic_plus',search='sym_keyboard_search_rounded',shift='sym_keyboard_shift_rounded',del_='sym_keyboard_delete_rounded',ret='sym_keyboard_return_rounded',smile='sym_keyboard_smiley_rounded',recent='ic_emoji_recents_rounded',face='ic_emoji_smileys_emotion_rounded',people='ic_emoji_people_body_rounded',food='ic_emoji_food_drink_rounded',act='ic_emoji_activities_rounded',obj='ic_emoji_objects_rounded',sym='ic_emoji_symbols_rounded',flag='ic_emoji_flags_rounded',emoti='ic_emoji_emoticons_rounded',check='ic_setup_check',num='sym_keyboard_numpad_key_lxx',gear='sym_keyboard_settings_rounded')
o={}
for k,f in N.items():
    t=(pathlib.Path(sys.argv[1])/(f+'.xml')).read_text()
    turn=re.search(r'<rotate.*?drawable="@drawable/(\w+)"',t,re.S)
    if turn: t=(pathlib.Path(sys.argv[1])/(turn[1]+'.xml')).read_text()
    w,h=(re.search(rf'viewport{x}="([\d.]+)"',t)[1] for x in('Width','Height'))
    g=re.search(r'<group([^>]*)>',t); tr=''
    if g:
        a=dict(re.findall(r'android:(\w+)="([-\d.]+)"',g[1])); tr=f"translate({a.get('translateX',0)} {a.get('translateY',0)}) scale({a.get('scaleX',1)} {a.get('scaleY',1)})"
    p=''.join('<path '+('fill="none" stroke="currentColor" stroke-width="%s" '%re.search(r'strokeWidth="([\d.]+)"',m)[1] if 'strokeWidth' in m and 'fillColor' not in m else '')+'d="'+re.search(r'pathData="([^"]+)"',m)[1]+'"/>' for m in re.findall(r'<path[^>]*>',t,re.S))
    if turn: tr=f'rotate(180 {float(w)/2} {float(h)/2}) '+tr
    o[k]=f'<svg viewBox="0 0 {w} {h}"><g transform="{tr}">{p}</g></svg>' if tr else f'<svg viewBox="0 0 {w} {h}">{p}</svg>'
print('const I='+json.dumps(o))
