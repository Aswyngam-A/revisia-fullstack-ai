import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import { registerWebComponents } from './app/shared/web-components/register';

bootstrapApplication(App, appConfig)
  .then((appRef) => registerWebComponents(appRef.injector)) // after startup: the elements can use Angular's injector
  .catch((err) => console.error(err));
