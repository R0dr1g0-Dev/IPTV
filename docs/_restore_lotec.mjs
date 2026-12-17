import fs from 'node:fs';
import { execSync } from 'node:child_process';
const proj = 'C:/Users/Rodrigo/AndroidStudioProjects/MeuAppIPTV/';
const git = (c) => execSync(c, { cwd: proj, encoding: 'utf8', maxBuffer: 20 * 1024 * 1024 });

// 1) DramaCatalogDb.kt: restaurar o bloco drama_episodes apagado no 4cb239c
{
  const p = 'app/src/main/java/com/romeu/meuappiptv/data/DramaCatalogDb.kt';
  const old = git(`git show 9b13d52:${p}`).replace(/\r\n/g, '\n');
  const cur = fs.readFileSync(proj + p, 'utf8').replace(/\r\n/g, '\n');
  const i = old.indexOf('@Entity(tableName = "drama_episodes"');
  if (i < 0) { console.log('1 bloco nao achado no git'); }
  else {
    const bloco = old.slice(i).trimEnd() + '\n';
    if (cur.includes('@Entity(tableName = "drama_episodes"')) console.log('1 ja existe');
    else {
      fs.writeFileSync(proj + p, cur.trimEnd() + '\n\n' + bloco);
      console.log('1 DramaEpisodeEntity+Dao restaurados');
    }
  }
}

// 2) DramaflixModels.kt: tirar @Query pendurados dos funchos órfãos
{
  const p = 'app/src/main/java/com/romeu/meuappiptv/data/DramaflixModels.kt';
  let s = fs.readFileSync(proj + p, 'utf8');
  const antes = s;
  // anotação seguida de (em branco) outra anotação/comentário/fim de interface = pendurado
  s = s.replace(/@[^\n]*\n[ \t]*\n(?=[ \t]*\/\/|[ \t]*@[^\n]*\n[ \t]*\}|^})/g, '');
  // caso específico conhecido:
  s = s.replace(/@Query\("DELETE FROM dramaflix_items"\)\n\n/, '');
  s = s.replace(/@Query\("SELECT extraData FROM recent_searches WHERE query = 'AUTH_NOME' LIMIT 1"\)\n\}/, '}');
  if (s !== antes) { fs.writeFileSync(proj + p, s); console.log('2 pendurados limpos'); }
  else console.log('2 nada a limpar');
}

// 3) varredura: outras anotações penduradas nos arquivos tocados pelo 4cb239c
{
  const files = git('git show 4cb239c --name-only --format=').split('\n').filter(f => f.endsWith('.kt'));
  let total = 0;
  for (const f of files) {
    let s = fs.readFileSync(proj + f, 'utf8');
    const antes = s;
    // anotação + linha em branco + (comentário | anotação | } ) => órfã
    s = s.replace(/@(?:Query|Insert|Update|Delete|Transaction|Composable|Dao|Entity)[^\n]*\n[ \t]*\n(?=[ \t]*(?:\/\/|@|\})|[ \t]*$)/gm, '');
    if (s !== antes) { fs.writeFileSync(proj + f, s); total++; console.log('3 limpo:', f); }
  }
  console.log('3 varredura:', total, 'arquivo(s)');
}