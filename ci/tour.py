exec(open('ci/tools.py').read())
start()
P='com.sharad.dhun/.SkinPictures'
def pic(n,x,w=2.5): sh(f'am start -n {P} {x}'); time.sleep(w); shot(n)
A='Metal,Cassette,Terminal,HiFi'; B='Glass,Vinyl,Accent,Ticker,Invisible'; C='Hud,Handheld,Paper'
for tag,bk in (('light','light'),('dark','dark')):
    for g,l in zip('abc',(A,B,C)): pic(f'gal_{tag}_{g}',f'--es back {bk} --es skins {l}')
for g,l in zip('abc',(A,B,C)): pic(f'gal_indic_{g}',f"--es back light --es skins {l} --es title 'মায়াবিনী ৰাতিৰ বুকুত' --es artist 'জুবিন গাৰ্গ' --ez playing false")
for g,l in zip('abc',(A,B,C)): pic(f'gal_hindi_{g}',f"--es back wall --es skins {l} --es title 'तुम ही हो, अब तुम ही हो ज़िंदगी अब तुम ही हो' --es artist 'अरिजीत सिंह, मिथुन' --ez still false")
for g,l in zip('abc',(A,B,C)): pic(f'gal_long_{g}',f"--es back light --es skins {l} --es title 'A Really Very Long Song Title (From the Original Motion Picture)' --es artist 'First Singer, Second Singer and the Third Singer' --ef at 1.0")
for q in ALL: pic('pic_'+q.lower(),f'--ez tile true --es skins {q}',2)
sh('input keyevent 4')
go('--es screen home',3); stress(12)
shot('end_alive')
