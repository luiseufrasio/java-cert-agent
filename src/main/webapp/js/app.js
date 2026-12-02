'use strict';

const state = {
    topics: [],        // [{number, name, objectives: [...]}]
    questions: [],
    selectedId: null,
    editor: null        // {options: [{text, explanation, ai}], answer}
};

const $ = id => document.getElementById(id);
const LETTERS = 'ABCDEF';

// ---------- helpers ----------

function escapeHtml(text) {
    return String(text ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

/** Plain text with `inline code`. */
function richText(text) {
    return escapeHtml(text).replace(/`([^`]+)`/g, '<code>$1</code>');
}

const JAVA_KEYWORDS = 'abstract|assert|boolean|break|byte|case|catch|char|class|continue|default|do|double|else|enum|extends|final|finally|float|for|if|implements|import|instanceof|int|interface|long|new|non-sealed|package|permits|private|protected|public|record|return|sealed|short|static|super|switch|synchronized|this|throw|throws|try|var|void|volatile|when|while|yield|true|false|null';
const TOKENS = new RegExp(
    '(//[^\\n]*|/\\*[\\s\\S]*?\\*/)' +           // 1 comment
    '|("(?:\\\\.|[^"\\\\\\n])*"|\'(?:\\\\.|[^\'\\\\])\')' + // 2 string or char
    '|\\b(' + JAVA_KEYWORDS + ')\\b' +            // 3 keyword
    '|\\b(\\d[\\d_]*(?:\\.\\d+)?[dDfFlL]?)\\b' +  // 4 number
    '|\\b([A-Z][A-Za-z0-9_]*)\\b', 'g');          // 5 type

function highlightJava(code) {
    let html = '';
    let last = 0;
    for (const m of code.matchAll(TOKENS)) {
        html += escapeHtml(code.slice(last, m.index));
        const cls = m[1] ? 'tok-com' : m[2] ? 'tok-str' : m[3] ? 'tok-kw' : m[4] ? 'tok-num' : 'tok-type';
        html += `<span class="${cls}">${escapeHtml(m[0])}</span>`;
        last = m.index + m[0].length;
    }
    return html + escapeHtml(code.slice(last));
}

async function api(path, body) {
    const options = body === undefined ? {} : {
        method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)
    };
    const response = await fetch('api/' + path, options);
    let data = null;
    try { data = await response.json(); } catch (e) { /* empty body */ }
    return {status: response.status, ok: response.ok, data};
}

function message(id, text, kind) {
    const el = $(id);
    el.textContent = text || '';
    el.className = 'message ' + (kind || 'info');
}

/** Disables a button and shows a spinner and the elapsed seconds while the agent works. */
function busy(button, label) {
    const original = button.querySelector('.label').textContent;
    const start = Date.now();
    button.disabled = true;
    button.classList.add('busy');
    const tick = () => button.querySelector('.label').textContent = `${label} ${Math.floor((Date.now() - start) / 1000)}s`;
    tick();
    const timer = setInterval(tick, 500);
    return () => {
        clearInterval(timer);
        button.disabled = false;
        button.classList.remove('busy');
        button.querySelector('.label').textContent = original;
        return ((Date.now() - start) / 1000).toFixed(1);
    };
}

function sectionNumber(name) {
    const section = state.topics.find(s => s.name === name);
    return section ? section.number : 99;
}

// ---------- tree ----------

function renderTree() {
    const tree = $('tree');
    tree.innerHTML = '';
    const sections = [...new Set(state.questions.map(q => q.section))]
        .sort((a, b) => sectionNumber(a) - sectionNumber(b));
    for (const section of sections) {
        const category = document.createElement('div');
        category.className = 'tree-category expanded';
        category.innerHTML = `<div class="tree-category-header" title="${escapeHtml(section)}">
                <span class="tree-chevron">&#x25BE;</span>
                <span class="tree-category-name">${sectionNumber(section)}. ${escapeHtml(section)}</span>
            </div><div class="tree-category-children"></div>`;
        category.querySelector('.tree-category-header').onclick = () => category.classList.toggle('expanded');
        const children = category.querySelector('.tree-category-children');
        for (const q of state.questions.filter(q => q.section === section)) {
            const item = document.createElement('button');
            item.type = 'button';
            item.className = 'tree-item' + (q.id === state.selectedId ? ' active' : '');
            const tag = q.origin === 'agent' ? '<span class="tree-tag agent">AI</span>'
                : q.origin === 'author' ? '<span class="tree-tag author">NEW</span>' : '';
            item.innerHTML = `<span class="tree-file-icon">&#x2263;</span><span class="tree-item-title">${escapeHtml(q.title)}</span>${tag}`;
            item.title = q.title;
            item.onclick = () => showQuestion(q.id);
            children.appendChild(item);
        }
        tree.appendChild(category);
    }
}

// ---------- question view ----------

function showQuestion(id) {
    const q = state.questions.find(x => x.id === id);
    if (!q) return;
    state.selectedId = id;
    renderTree();
    $('editor-view').classList.add('hidden');
    $('question-view').classList.remove('hidden');

    $('q-section').textContent = `${sectionNumber(q.section)}. ${q.section}`;
    $('q-title').textContent = q.title;
    const origin = {seed: 'Seed question', author: 'Written by a person', agent: 'Drafted by the generator agent'}[q.origin] || q.origin;
    $('q-meta').innerHTML = `<span class="badge ${q.origin === 'agent' ? 'agent' : ''}">${escapeHtml(origin)}</span>`
        + (q.explanations.length ? '<span class="badge success">explained option by option</span>' : '');
    $('q-objective').textContent = q.objective || '';
    $('q-objective').classList.toggle('hidden', !q.objective);
    $('q-statement').innerHTML = richText(q.statement);
    $('q-code').innerHTML = highlightJava(q.code || '');
    $('q-code').classList.toggle('hidden', !q.code);

    const list = $('q-options');
    list.className = 'quiz-options';
    list.innerHTML = '';
    q.options.forEach((option, i) => {
        const li = document.createElement('li');
        li.className = 'quiz-option' + (i === q.answer ? ' correct' : '');
        li.innerHTML = `<div class="option-text">${escapeHtml(option)}</div>`
            + `<div class="option-explanation">${richText(q.explanations[i] || (i === q.answer ? 'Correct.' : 'Wrong.'))}</div>`;
        li.onclick = () => {
            if (list.classList.contains('revealed')) return;
            list.querySelectorAll('.quiz-option').forEach(o => o.classList.remove('selected'));
            li.classList.add('selected');
        };
        list.appendChild(li);
    });
    window.scrollTo({top: 0});
}

$('reveal').onclick = () => $('q-options').classList.add('revealed');
$('reset').onclick = () => {
    const list = $('q-options');
    list.classList.remove('revealed');
    list.querySelectorAll('.quiz-option').forEach(o => o.classList.remove('selected'));
};

// ---------- editor ----------

/** CodeMirror theme for the page theme, as in the java-cert app. */
function cmTheme() {
    return document.documentElement.getAttribute('data-theme') === 'dark' ? 'dracula' : 'idea';
}

/**
 * The code field: CodeMirror 5 with the Java 21 keywords, like the java-cert app. If the
 * CodeMirror script did not load, it stays a plain textarea and everything still works.
 */
const codeEditor = (function () {
    if (typeof CodeMirror === 'undefined') return null;
    const java = CodeMirror.mimeModes['text/x-java'];
    if (java && java.keywords) ['yield', 'sealed', 'permits', 'record', 'var'].forEach(k => java.keywords[k] = true);
    CodeMirror.defineMode('java21', config => CodeMirror.overlayMode(CodeMirror.getMode(config, 'text/x-java'), {
        token(stream) {
            if (stream.match('non-sealed')) return 'keyword';
            while (stream.next() != null) if (stream.match('non-sealed', false)) return null;
            return null;
        }
    }));
    return CodeMirror.fromTextArea($('f-code'), {
        mode: 'java21',
        theme: cmTheme(),
        lineNumbers: true,
        indentUnit: 4,
        tabSize: 4,
        indentWithTabs: false,
        matchBrackets: true,
        autoCloseBrackets: true,
        lineWrapping: false,
        viewportMargin: Infinity,
        extraKeys: {Tab: cm => cm.somethingSelected() ? cm.execCommand('indentMore') : cm.replaceSelection('    ')}
    });
})();

function getCode() {
    return codeEditor ? codeEditor.getValue() : $('f-code').value;
}

function setCode(code) {
    if (!codeEditor) { $('f-code').value = code; autosize($('f-code')); return; }
    codeEditor.setValue(code);
    codeEditor.clearHistory();
    codeEditor.refresh();   // it may have been created while the editor view was hidden
}

function objectiveOptions(select, placeholder) {
    select.innerHTML = `<option value="">${placeholder}</option>` + state.topics.map(s =>
        `<optgroup label="${s.number}. ${escapeHtml(s.name)}">`
        + s.objectives.map(o => `<option value="${escapeHtml(o)}">${escapeHtml(o.length > 110 ? o.slice(0, 107) + '...' : o)}</option>`).join('')
        + '</optgroup>').join('');
}

function openEditor() {
    state.selectedId = null;
    renderTree();
    $('question-view').classList.add('hidden');
    $('editor-view').classList.remove('hidden');
    fillEditor({title: '', statement: '', code: '', objective: $('gen-objective').value,
        options: ['', '', '', ''], explanations: [], answer: -1, origin: 'author'});
    message('gen-message', '');
    message('editor-message', '');
}

function fillEditor(q) {
    $('f-objective').value = q.objective || '';
    $('f-title').value = q.title || '';
    $('f-statement').value = q.statement || '';
    setCode(q.code || '');
    state.editor = {
        origin: q.origin || 'author',
        answer: q.answer,
        options: q.options.map((text, i) => ({text, explanation: q.explanations[i] || '', ai: false}))
    };
    $('review').classList.add('hidden');
    renderOptions();
    autosize($('f-statement'));
}

function renderOptions() {
    const box = $('f-options');
    box.innerHTML = '';
    state.editor.options.forEach((option, i) => {
        const row = document.createElement('div');
        row.className = 'option-row' + (i === state.editor.answer ? ' correct' : '');
        row.innerHTML = `
            <div class="option-letter">${LETTERS[i]}<input type="radio" name="answer" title="Correct answer" ${i === state.editor.answer ? 'checked' : ''}>
                ${state.editor.options.length > 2 ? `<button type="button" class="option-remove" title="Remove option ${LETTERS[i]}">&times;</button>` : ''}</div>
            <div class="option-fields">
                <textarea class="mono option" rows="${Math.max(1, option.text.split('\n').length)}" placeholder="Option ${LETTERS[i]}">${escapeHtml(option.text)}</textarea>
                <textarea class="explanation ${option.ai ? 'ai-filled' : ''}" rows="2" placeholder="Why is ${LETTERS[i]} right or wrong? (the reviewer agent can write it)">${escapeHtml(option.explanation)}</textarea>
            </div>`;
        row.querySelector('input').onchange = () => { readOptions(); state.editor.answer = i; renderOptions(); };
        row.querySelector('textarea.option').oninput = e => option.text = e.target.value;
        row.querySelector('textarea.explanation').oninput = e => { option.explanation = e.target.value; option.ai = false; e.target.classList.remove('ai-filled'); };
        const remove = row.querySelector('.option-remove');
        if (remove) remove.onclick = () => {
            readOptions();
            state.editor.options.splice(i, 1);
            if (state.editor.answer === i) state.editor.answer = -1;
            else if (state.editor.answer > i) state.editor.answer--;
            renderOptions();
        };
        box.appendChild(row);
    });
    $('add-option').disabled = state.editor.options.length >= 6;
    box.querySelectorAll('textarea').forEach(autosize);
}

/** Grows a textarea to fit its text, so explanations are never cut off. */
function autosize(textarea) {
    const fit = () => { textarea.style.height = 'auto'; textarea.style.height = (textarea.scrollHeight + 2) + 'px'; };
    if (!textarea.dataset.autosize) {
        textarea.dataset.autosize = 'on';
        textarea.addEventListener('input', fit);
    }
    fit();
}

function readOptions() {
    $('f-options').querySelectorAll('.option-row').forEach((row, i) => {
        state.editor.options[i].text = row.querySelector('textarea.option').value;
        state.editor.options[i].explanation = row.querySelector('textarea.explanation').value;
    });
}

/** The question as the form shows it. */
function editorQuestion() {
    readOptions();
    const objective = $('f-objective').value;
    const section = state.topics.find(s => s.objectives.includes(objective));
    const explanations = state.editor.options.map(o => o.explanation.trim());
    return {
        id: null,
        section: section ? section.name : '',
        objective,
        title: $('f-title').value.trim(),
        statement: $('f-statement').value.trim(),
        code: getCode().replace(/\s+$/, ''),
        options: state.editor.options.map(o => o.text.trim()),
        answer: state.editor.answer,
        explanations: explanations.some(e => e) ? explanations : [],
        origin: state.editor.origin
    };
}

$('new-question').onclick = openEditor;
$('cancel').onclick = () => showQuestion(state.questions[0].id);
$('add-option').onclick = () => {
    readOptions();
    state.editor.options.push({text: '', explanation: '', ai: false});
    renderOptions();
};

$('generate').onclick = async () => {
    const objective = $('gen-objective').value;
    if (!objective) {
        message('gen-message', 'Pick an exam objective first.', 'error');
        return;
    }
    message('gen-message', 'The generator agent is writing a question...');
    const done = busy($('generate'), 'Generating...');
    const {ok, data} = await api('generations', {objective}).catch(() => ({ok: false, data: null}));
    const seconds = done();
    if (!ok) {
        message('gen-message', (data && data.error) || 'The generator agent failed.', 'error');
        return;
    }
    fillEditor(data.question);
    message('gen-message', `Draft written in ${seconds}s. Check it before saving: the model can be wrong.`);
    if (data.review) {
        showReview(data.review);
        message('gen-message', `Draft written and reviewed by the second agent in ${seconds}s.`);
    }
};

$('review-btn').onclick = async () => {
    const question = editorQuestion();
    message('editor-message', 'The reviewer agent is checking the question...');
    const done = busy($('review-btn'), 'Reviewing...');
    const {status, ok, data} = await api('reviews', question).catch(() => ({status: 0, ok: false, data: null}));
    const seconds = done();
    if (status === 404) {
        message('editor-message', 'There is no reviewer agent in this step yet.', 'error');
        return;
    }
    if (!ok) {
        message('editor-message', (data && data.error) || 'The reviewer agent failed.', 'error');
        return;
    }
    showReview(data);
    message('editor-message', `Reviewed in ${seconds}s.`);
};

function showReview(review) {
    readOptions();
    const marked = state.editor.answer;
    const box = $('review');
    box.classList.remove('hidden', 'ok', 'wrong');
    box.classList.add(review.correct ? 'ok' : 'wrong');
    $('review-verdict').textContent = marked < 0
        ? (review.suggestedAnswer >= 0 ? `No option is marked. The reviewer says ${LETTERS[review.suggestedAnswer]} is correct.` : 'No option is marked as correct.')
        : review.correct ? `✓ The marked answer (${LETTERS[marked]}) is correct.`
        : `✗ The marked answer (${LETTERS[marked]}) looks wrong.`;
    $('review-evidence').innerHTML = review.checkedBy === 'run'
        ? `Checked by compiling and running the code on Java 21. Real result: <pre>${escapeHtml(review.realResult)}</pre>`
            + (review.suggestedAnswer < 0 ? '<br><b>No option states this result: add it as an option.</b>' : '')
        : review.realResult
            ? `The code ran on Java 21 (<pre>${escapeHtml(review.realResult)}</pre>), but no option states that result, so the verdict is the model's judgment only.`
            : 'There is no complete program to run, so the verdict is the model\'s judgment only.';
    $('review-feedback').innerHTML = richText(review.feedback || '');

    const fix = review.suggestedAnswer >= 0 && review.suggestedAnswer !== marked;
    $('review-fix').classList.toggle('hidden', !fix);
    if (fix) {
        const button = $('apply-suggestion');
        button.textContent = `Mark ${LETTERS[review.suggestedAnswer]} as correct`;
        button.onclick = () => {
            readOptions();
            state.editor.answer = review.suggestedAnswer;
            renderOptions();
            $('review-fix').classList.add('hidden');
        };
    }
    (review.explanations || []).forEach((text, i) => {
        if (state.editor.options[i] && text) {
            state.editor.options[i].explanation = text;
            state.editor.options[i].ai = true;
        }
    });
    renderOptions();
}

$('save').onclick = async () => {
    const {ok, data} = await api('questions', editorQuestion());
    if (!ok) {
        message('editor-message', (data && data.error) || 'Could not save.', 'error');
        return;
    }
    state.questions.push(data);
    showQuestion(data.id);
};

// ---------- chrome ----------

$('theme-toggle').onclick = () => {
    const next = document.documentElement.getAttribute('data-theme') === 'blue' ? 'dark' : 'blue';
    document.documentElement.setAttribute('data-theme', next);
    try { localStorage.setItem('agent-theme', next); } catch (e) { /* private mode */ }
    if (codeEditor) codeEditor.setOption('theme', cmTheme());
};

$('sidebar-toggle').onclick = () => $('sidebar').classList.toggle('collapsed');

(async function init() {
    const [info, topics, questions] = await Promise.all([api('info'), api('topics'), api('questions')]);
    $('llm').textContent = `${info.data.provider} · ${info.data.model}`;
    $('jdk').textContent = info.data.java.replace(', Inc.', '').replace(' Systems', '');
    state.topics = topics.data;
    state.questions = questions.data;
    objectiveOptions($('gen-objective'), 'Pick an exam objective...');
    objectiveOptions($('f-objective'), 'Pick the exam objective this question tests...');
    // Deep links for the demo: #new opens the editor, #s2 opens a question.
    if (location.hash === '#new') openEditor();
    else showQuestion((state.questions.find(q => '#' + q.id === location.hash) || state.questions[0]).id);
})();
