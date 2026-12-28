// Maakt docs/COMMANDOS.md uit de plugin.yml van alle modules. Gebruik (vanuit de projectmap): node tools/commandos.js
const fs = require('fs');
const strip = s => (s || '').trim().replace(/^"|"$/g, '').replace(/\|/g, '\\|');
let out = '# Alle commando\'s\n\nGemaakt met `node tools/commandos.js` uit de `plugin.yml`-bestanden; pas die aan en niet dit bestand.\n'
    + 'Een commando zonder recht mag iedereen gebruiken. Rechten op `.admin` heeft standaard alleen een operator.\n';
const modules = fs.readdirSync('.').filter(d => fs.existsSync(d + '/src/main/resources/plugin.yml'))
    .sort((a, b) => (b === 'KMCCore') - (a === 'KMCCore') || a.localeCompare(b));
for (const m of modules) {
    const cmds = []; let on = false;
    for (const l of fs.readFileSync(m + '/src/main/resources/plugin.yml', 'utf8').split(/\r?\n/)) {
        if (/^\S/.test(l)) on = l.startsWith('commands:');
        else if (on && /^  [\w-]+:\s*$/.test(l)) cmds.push({ name: l.trim().slice(0, -1) });
        else if (on && cmds.length) { const k = l.match(/^    (\w+):\s*(.*)$/); if (k) cmds[cmds.length - 1][k[1]] = k[2]; }
    }
    if (!cmds.length) continue;
    out += `\n## ${m}\n\n| Commando | Gebruik | Wat | Recht |\n|---|---|---|---|\n`;
    for (const c of cmds) {
        const alias = strip(c.aliases).replace(/[\[\]]/g, '');
        out += `| \`/${c.name}\`${alias ? ' (' + alias.split(/,\s*/).map(a => '/' + a).join(', ') + ')' : ''} | \`${strip(c.usage)}\` | ${strip(c.description)} | ${strip(c.permission) || 'iedereen'} |\n`;
    }
}
fs.writeFileSync('docs/COMMANDOS.md', out);
