#!/usr/bin/env python3
"""Melatih pengenal maksud perintah (regresi logistik multinomial atas n-gram huruf + kata).
Jalankan: python3 tools/train_intent.py  ->  src/main/resources/job_mod/intent.bin
Ekstraksi fitur HARUS sama dengan IntentModel.java."""
import random, re, struct
import numpy as np

DIM = 4096
random.seed(7)
np.random.seed(7)

CORE = {
 'follow': ["ikut","ikuti aku","ikutin gue","follow aku","follow me","temani aku","temenin gue","dampingi saya","bareng aku","jalan bersamaku","buntuti aku","ayo ikut","ikut bersamaku","susul aku terus","iringi aku","jangan jauh jauh dariku","tetap di dekatku","nempel aku","ekori aku","kita jalan bareng"],
 'stay': ["diam","diam di sini","tunggu di sini","tunggu sebentar","jangan bergerak","jangan ke mana mana","tetap di tempat","stay","berdiri di situ","jaga posisi","stand by","nunggu di sini","menetap dulu di sini","jangan pindah","diem dulu","istirahat di tempat","jangan pergi"],
 'wander': ["jalan bebas","bebas saja","jalan jalan","keliling","keliling sendiri","jelajahi","eksplorasi","explore","muter muter","main sendiri","pergi sesukamu","terserah kamu mau ke mana","bersantai sana","jalan sendiri","patroli bebas"],
 'come': ["ke sini","kesini","kemari","sini","datang ke aku","mendekat","dekati aku","hampiri saya","balik ke aku","merapat","come here","pulang ke aku","ke tempatku","ke posisiku","balik sini","sini dulu"],
 'chop': ["tebang pohon","tebang kayu","cari kayu","ambil kayu","kumpulkan kayu","potong pohon","babat pohon","butuh kayu","perlu kayu","stok kayu","cariin log","ambilin kayu","nebang","panen kayu","minta kayu","kayu kita habis"],
 'mine': ["tambang {o}","cari {o}","gali {o}","ambil {o}","butuh {o}","perlu {o}","cariin {o}","nambang {o}","menambang {o}","tambangin {o}","pengen {o}","minta {o}","stok {o} habis","kumpulkan {o}","mine {o}","korek {o}"],
 'strip': ["gali terowongan","buat terowongan","bikin terowongan","strip mine","strip mining","buat lorong tambang","gali lorong","gali lurus ke depan","branch mining","bikin jalur tambang","korek lorong","terowongan panjang"],
 'fish': ["mancing","memancing","pancing ikan","cari ikan","tangkap ikan","nyari ikan","lempar kail","ayo mancing","mancingin ikan","fishing","ambil ikan dari sungai","pancing di danau"],
 'farm': ["bertani","panen","panen gandum","urus ladang","rawat kebun","urus tanaman","panen wortel","panen kentang","farming","garap sawah","tanam ulang ladang","beresin kebun","urusin pertanian"],
 'torch': ["pasang obor","taruh obor","terangi area","kasih penerangan","terangi gua","gelap sekali pasang lampu","bikin terang","sebar obor","letakkan obor di sekitar","pasangin obor","biar tidak gelap"],
 'collect': ["kumpulkan barang","pungut item","ambil drop","punguti barang jatuh","beresin item","ambil barang di tanah","collect item","kumpulin drop","bersihkan barang berceceran","ambil semua yang jatuh"],
 'craft': ["buat {i}","bikin {i}","buatkan {i}","bikinin {i}","craft {i}","rakit {i}","rakitkan {i}","susun {i}","produksi {i}","siapkan {i}","butuh {i} buatkan","bikin {i} buat aku","tolong buat {i}"],
 'smelt': ["lebur {s}","leburkan {s}","masak {s}","masakin {s}","bakar {s}","panggang {s}","smelt {s}","olah {s} di tungku","lelehkan {s}","matangkan {s}","proses {s} di furnace","cairkan {s}"],
 'defend': ["serang","serang musuh","lawan monster","bunuh zombie","bantu aku","bantuin gue bertarung","lindungi aku","jaga aku","hajar dia","habisi skeleton","aku diserang","tolong dikeroyok","backup aku","basmi mob itu","pertahankan aku","ada musuh lawan"],
 'stop': ["berhenti","stop","cukup","sudah cukup","batalkan","batal","udahan","hentikan","cancel","jangan diteruskan","selesai dulu","udah stop kerja","sudahi saja"],
 'camp': ["buat kemah","bikin kemah","dirikan tenda","pasang tenda","bangun perkemahan","berkemah","kita kemah di sini","buat tempat istirahat","siapkan camp","bermalam di sini","nginep di sini","gelar tenda","bikin camp"],
 'unpack': ["bongkar kemah","bongkar tenda","beresin kemah","gulung tenda","angkat kemah","rapikan perkemahan","cabut tenda","lipat tenda","tutup camp","kemasi kemah"],
 'horse': ["cari kuda","jinakkan kuda","ambil kuda","bawa kuda","tangkap kuda","ajak kuda","jinakin kuda itu","kita perlu kuda","cari tunggangan","pelihara kuda liar","ada kuda ambil"],
 'status': ["status","apa kabar","gimana kabarmu","bagaimana keadaanmu","kondisimu gimana","kamu sehat","lapor kondisi","darahmu berapa","kamu lapar gak","sedang apa kamu","lagi ngapain","progres gimana"],
 'greet': ["halo","hai","hei","yo","selamat pagi","selamat siang","selamat sore","selamat malam","halo job","pagi","assalamualaikum","hello","hi","ketemu lagi kita"],
 'thanks': ["terima kasih","makasih","thanks","thank you","trims","kerja bagus","bagus sekali","mantap","keren","hebat kamu","good job","kamu membantu sekali","sip makasih"],
}
ORES = ["diamond","berlian","besi","iron","emas","gold","batubara","coal","redstone","lapis","emerald","tembaga","batu","kuarsa"]
ITEMS = ["pickaxe batu","pickaxe besi","beliung","kapak","pedang besi","pedang","sekop","cangkul","obor","meja kerja","tungku","perisai","busur","panah","peti","roti","tongkat","papan","joran","crafting table"]
SMELTS = ["besi","emas","raw iron","daging","ayam","ikan","pasir","tembaga","kentang","batu","bijih besi","sapi"]
CHAT_CORE = ["aku {f}","gue {f}","tadi {f}","kemarin {f}","nanti {f}","menurutmu {f}","kamu {q}","jangan {v}","tidak usah {v}","gak usah {v}","apa itu {n}","kenapa {n} {a}","{n} nya {a}","aku suka {n}","aku tidak suka {n}","rumahku {a}","{n} itu {a}","besok kita {v}","cerita soal {n}","temanku {f}","aku takut {n}"]
FEEL = ["capek","senang","bosan","lagi sibuk","baru pulang","ngantuk","mati kena lava","dapat diamond","bangun rumah","mau makan","lupa naruh barang","kesasar","lagi santai","jatuh dari tebing","mimpi aneh"]
Q = ["siapa","suka apa","pernah ke nether","bisa nyanyi","umur berapa","tahu cerita lucu","punya teman","takut gelap"]
VERB = ["ikut aku","tebang pohon","serang","gali","mancing","ambil barang","pasang obor","buat rumah","ke sana","masak","tambang","panen","berhenti bicara"]
NOUN = ["creeper","lava","nether","desa","gunung","hujan","malam","kucing","rumah","laut","enderman","hutan","server","musik"]
ADJ = ["bagus","jelek","seram","aneh","keren banget","rusak","besar","jauh","berisik","indah","lag"]
PRE = ["","","","tolong ","coba ","bisa ","ayo ","job ","bro ","eh ","gue mau kamu ","aku minta kamu ","sekarang "]
SUF = ["","",""," dong"," ya"," deh"," yuk"," sekarang"," dulu"," bro"," cepetan"," please"," gih"]

def typo(s):
    if len(s) < 5:
        return s
    i = random.randrange(1, len(s) - 2)
    k = random.random()
    if k < .33:
        return s[:i] + s[i+1:]
    if k < .66:
        return s[:i] + s[i+1] + s[i] + s[i+2:]
    return s[:i] + s[i] + s[i:]

def build():
    data = []
    for label, cores in CORE.items():
        rows = []
        for c in cores:
            slot = ORES if '{o}' in c else ITEMS if '{i}' in c else SMELTS if '{s}' in c else [None]
            for v in slot:
                rows.append(c.replace('{o}', v or '').replace('{i}', v or '').replace('{s}', v or ''))
        random.shuffle(rows)
        for n in range(420):
            s = random.choice(PRE) + rows[n % len(rows)] + (f" {random.randint(1,64)}" if label in ('chop','mine','strip','craft','smelt','fish') and random.random() < .3 else "") + random.choice(SUF)
            if random.random() < .15:
                s = typo(s)
            data.append((label, s))
    for _ in range(1600):
        c = random.choice(CHAT_CORE)
        s = c.format(f=random.choice(FEEL), q=random.choice(Q), v=random.choice(VERB), n=random.choice(NOUN), a=random.choice(ADJ))
        if random.random() < .1:
            s = typo(s)
        data.append(('chat', s + random.choice(["","",""," nih"," sih"," ya"," deh"])))
    random.shuffle(data)
    return data

def normalize(s):
    s = re.sub(r'[0-9]+', '0', s.lower())
    return re.sub(r'[^a-z0-9]+', ' ', s).strip()

def fnv(s):
    h = 2166136261
    for b in s.encode():
        h = ((h ^ b) * 16777619) & 0xffffffff
    return h

def features(s):
    words = normalize(s).split()
    grams = []
    for i, w in enumerate(words):
        grams.append('w:' + w)
        if i:
            grams.append('b:' + words[i-1] + ' ' + w)
        p = '<' + w + '>'
        for n in (2, 3, 4):
            grams += [p[j:j+n] for j in range(len(p) - n + 1)]
    v = np.zeros(DIM, np.float32)
    for g in grams:
        v[fnv(g) % DIM] += 1
    norm = np.linalg.norm(v)
    return v / norm if norm else v

def main():
    data = build()
    labels = sorted({l for l, _ in data})
    X = np.stack([features(s) for _, s in data])
    y = np.array([labels.index(l) for l, _ in data])
    W = np.zeros((len(labels), DIM), np.float32)
    b = np.zeros(len(labels), np.float32)
    lr, l2, batch = 4.0, 3e-5, 128
    for epoch in range(40):
        order = np.random.permutation(len(y))
        loss = 0
        for i in range(0, len(y), batch):
            idx = order[i:i+batch]
            z = X[idx] @ W.T + b
            z -= z.max(1, keepdims=True)
            p = np.exp(z)
            p /= p.sum(1, keepdims=True)
            loss += -np.log(p[np.arange(len(idx)), y[idx]] + 1e-9).sum()
            p[np.arange(len(idx)), y[idx]] -= 1
            W -= lr * (p.T @ X[idx] / len(idx) + l2 * W)
            b -= lr * p.mean(0)
    out = 'src/main/resources/job_mod/intent.bin'
    with open(out, 'wb') as f:
        f.write(struct.pack('>4sii', b'JMI1', len(labels), DIM))
        for l in labels:
            f.write(struct.pack('>H', len(l)) + l.encode())
        f.write(b.astype('>f4').tobytes())
        f.write(W.astype('>f4').tobytes())
    dev = [l.rstrip('\n').split('\t') for l in open('tools/dev.tsv')]
    pred = [W @ features(s) + b for _, s in dev]
    prob = [np.exp(z - z.max()) / np.exp(z - z.max()).sum() for z in pred]
    print(f'contoh latih {len(data)}, loss {loss/len(data):.3f}, akurasi latih {(np.argmax(X@W.T+b,1)==y).mean():.3f}')
    for t in (0.3, 0.45, 0.6, 0.75):
        right = sum((labels[p.argmax()] if p.max() >= t else 'chat') == l for (l, _), p in zip(dev, prob))
        false = sum(l == 'chat' and labels[p.argmax()] != 'chat' and p.max() >= t for (l, _), p in zip(dev, prob))
        print(f'  ambang {t}: dev benar {right}/{len(dev)}, aksi salah {false}')

if __name__ == '__main__':
    main()
