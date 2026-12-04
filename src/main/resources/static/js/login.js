const form = document.getElementById('searchForm'),
  input = document.getElementById('searchKey');

async function login() {
  const curSearchKey = input.value;
  if (!curSearchKey) {
    return;
  }

  try {
    const r = await fetch('/api/login', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ curSearchKey }),
    });

    if(r.status == "404"){
      return;
    }
    const data = await r.json();

    if (!r.ok) {
      return;
    }

    location.href = data.redirect || '/feed';
  } catch (e) {
        console.error('异常信息:', e);
  }
}

form.addEventListener('submit', (e) => {
  e.preventDefault();
  login();
});
