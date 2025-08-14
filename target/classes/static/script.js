// merged frontend script with markdown rendering, typing effect, image support, and animations
const chat = document.getElementById('chat');
const inp = document.getElementById('inp');
const send = document.getElementById('send');
const history = [{ role: 'system', content: 'You are a helpful assistant. Reply in Markdown. Use image URLs with markdown syntax when relevant.' }];

function addRow(who, contentHtml, isHtml=false) {
  const row = document.createElement('div'); row.className = 'row ' + who;
  const avatar = document.createElement('div'); avatar.className = 'avatar ' + who;
  const bubble = document.createElement('div'); bubble.className = 'bubble';
  if (isHtml) {
    const wrapper = document.createElement('div'); wrapper.className = 'msg-html'; wrapper.innerHTML = contentHtml;
    bubble.appendChild(wrapper);
  } else {
    // Detect Markdown image format: ![alt](url)
    const imageRegex = /!\[([^\]]*)\]\((https?:\/\/[^\s)]+)\)/g;
    
    if (imageRegex.test(contentHtml)) {
      // Replace Markdown with HTML <img>
      const htmlMessage = contentHtml.replace(imageRegex, '<img src="$2" alt="$1" style="max-width: 200px; border-radius: 10px; animation: fadeIn 0.5s ease;">');
      bubble.innerHTML = htmlMessage;
    } else {
      bubble.textContent = contentHtml;
    }
  }
  if (who === 'user') { row.appendChild(bubble); row.appendChild(avatar); } else { row.appendChild(avatar); row.appendChild(bubble); }
  chat.appendChild(row); chat.scrollTop = chat.scrollHeight;
  return { row, bubble };
}

function addTyping() {
  return addRow('bot', '<div class="typing"><span class="dot"></span><span class="dot"></span><span class="dot"></span></div>', true);
}

async function renderMarkdownToBubble(bubbleElement, markdown) {
  const html = marked.parse(markdown);
  bubbleElement.innerHTML = '';
  const container = document.createElement('div'); container.className = 'msg-html';
  bubbleElement.appendChild(container);
  // type-in effect for HTML: reveal by characters
  let i = 0; const text = html;
  return new Promise(res => {
    const id = setInterval(() => {
      container.innerHTML = text.slice(0, i++);
      chat.scrollTop = chat.scrollHeight;
      if (i >= text.length) { clearInterval(id); res(); }
    }, 6);
  });
}

function addTrail(x, y) { const d = document.createElement('div'); d.className = 'trail'; d.style.left = (x - 5) + 'px'; d.style.top = (y - 5) + 'px'; document.body.appendChild(d); setTimeout(() => d.remove(), 600); }
document.addEventListener('click', e => addTrail(e.clientX, e.clientY));
send.addEventListener('mousemove', e => { const r = send.getBoundingClientRect(); send.style.setProperty('--x', (e.clientX - r.left) + 'px'); send.style.setProperty('--y', (e.clientY - r.top) + 'px'); });

async function sendMessage(text) {
  history.push({ role: 'user', content: text });
  addRow('user', text, false);
  const typing = addTyping();
  try {
    const res = await fetch('/chat', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ messages: history }) });
    const data = await res.json();
    typing.row.remove();
    const reply = data.reply || '(no reply)';
    const b = addRow('bot', '', false).bubble;
    await renderMarkdownToBubble(b, reply);
    history.push({ role: 'assistant', content: reply });
  } catch (e) {
    typing.row.remove();
    addRow('bot', 'Error: ' + e.message, false);
  }
}

send.addEventListener('click', () => { const t = inp.value.trim(); if (!t) return; inp.value = ''; sendMessage(t); });
inp.addEventListener('keydown', e => { if (e.key === 'Enter') send.click(); });

// intro
(async () => { const t = addRow('bot', '', false).bubble; await renderMarkdownToBubble(t, '**Hi!** I am your assistant. Ask me anything.'); })();
