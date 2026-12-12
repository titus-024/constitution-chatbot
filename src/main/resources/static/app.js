const form = document.getElementById('chat-form');
const input = document.getElementById('user-input');
const messagesContainer = document.getElementById('messages');
const welcomeScreen = document.getElementById('welcome-screen');
const sendBtn = document.getElementById('send-btn');
const historyList = document.getElementById('history-list');

// --- LOCAL STORAGE SETUP ---
let currentChatId = Date.now().toString();
let allChats = JSON.parse(localStorage.getItem('katiba_chats')) || {};

function init() {
    renderHistory();
    const urlParams = new URLSearchParams(window.location.search);
    const chatIdFromUrl = urlParams.get('chat');
    if (chatIdFromUrl && allChats[chatIdFromUrl]) {
        loadChat(chatIdFromUrl);
    }
}

input.addEventListener('input', () => {
    input.style.height = 'auto';
    input.style.height = (input.scrollHeight) + 'px';
});

input.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault();
        form.requestSubmit();
    }
});

form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const question = input.value.trim();
    if (!question) return;
    await askQuestion(question);
});

document.querySelectorAll('.suggestion-card').forEach(card => {
    card.addEventListener('click', () => {
        input.value = card.dataset.q;
        form.requestSubmit();
    });
});

async function askQuestion(question) {
    if (welcomeScreen) welcomeScreen.classList.add('hidden');

    addMessage(question, 'user');
    saveMessageToStorage('user', question);

    input.value = '';
    input.style.height = 'auto';
    sendBtn.disabled = true;

    const loadingEl = addLoading();

    try {
        const res = await fetch('/api/chat', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ message: question })
        });

        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        const data = await res.json();

        loadingEl.remove();
        addMessage(data.reply, 'bot');
        saveMessageToStorage('bot', data.reply);
        renderHistory();

    } catch (err) {
        loadingEl.remove();
        addMessage('Sorry, something went wrong. Please try again.', 'bot');
        console.error(err);
    } finally {
        sendBtn.disabled = false;
        input.focus();
    }
}

function addMessage(text, sender) {
    const wrapper = document.createElement('div');
    wrapper.className = `msg-container msg-${sender}`;

    const avatar = document.createElement('div');
    avatar.className = 'avatar';
    avatar.textContent = sender === 'user' ? 'U' : 'KE';

    const content = document.createElement('div');
    content.className = 'msg-content';

    if (sender === 'bot') {
        let html = marked.parse(text || '');
        html = decorateCitations(html);
        content.innerHTML = html;
    } else {
        content.textContent = text;
    }

    wrapper.appendChild(avatar);
    wrapper.appendChild(content);
    messagesContainer.appendChild(wrapper);

    scrollToBottom();
    return wrapper;
}

function addLoading() {
    const wrapper = document.createElement('div');
    wrapper.className = 'msg-container msg-bot';

    const avatar = document.createElement('div');
    avatar.className = 'avatar';
    avatar.textContent = 'KE';

    const content = document.createElement('div');
    content.className = 'msg-content loading';
    content.innerHTML = '<div class="dot"></div><div class="dot"></div><div class="dot"></div>';

    wrapper.appendChild(avatar);
    wrapper.appendChild(content);
    messagesContainer.appendChild(wrapper);

    scrollToBottom();
    return wrapper;
}

function decorateCitations(html) {
    html = html.replace(/【\s*(Article\s*)?(\d+[A-Za-z()0-9.]*)\s*】/g,
        '<span class="article-badge">Art. $2</span>');
    html = html.replace(/\bArticle\s+(\d+[A-Za-z()0-9.]*)/g,
        '<span class="article-badge">Art. $1</span>');
    return html;
}

function scrollToBottom() {
    messagesContainer.scrollTop = messagesContainer.scrollHeight;
}

// --- HISTORY ---

function saveMessageToStorage(sender, text) {
    if (!allChats[currentChatId]) {
        allChats[currentChatId] = {
            title: sender === 'user' ? text : 'New Chat',
            messages: []
        };
    }
    allChats[currentChatId].messages.push({ sender, text });
    localStorage.setItem('katiba_chats', JSON.stringify(allChats));
}

function renderHistory() {
    historyList.innerHTML = '';
    const sortedIds = Object.keys(allChats).sort((a, b) => b - a);

    sortedIds.forEach(id => {
        const chat = allChats[id];
        const div = document.createElement('div');
        div.className = 'history-item';
        div.textContent = chat.title.length > 25 ? chat.title.substring(0, 25) + '...' : chat.title;
        div.onclick = () => loadChat(id);
        historyList.appendChild(div);
    });
}

function loadChat(id) {
    currentChatId = id;
    welcomeScreen.classList.add('hidden');
    messagesContainer.innerHTML = '';

    allChats[id].messages.forEach(msg => {
        addMessage(msg.text, msg.sender);
    });
}

function startNewChat() {
    currentChatId = Date.now().toString();
    messagesContainer.innerHTML = '';
    if (welcomeScreen) welcomeScreen.classList.remove('hidden');
    input.focus();
    renderHistory();
}

init();